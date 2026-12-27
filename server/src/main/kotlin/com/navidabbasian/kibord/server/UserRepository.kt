package com.navidabbasian.kibord.server

import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.sql.DataSource

interface UserRepository {
    /** تهی یعنی یوزرنیم قبلاً گرفته شده */
    fun create(username: String, displayName: String, passwordHash: String?, isGuest: Boolean): User?
    fun register(username: String, displayName: String, hash: String, guest: UUID?): User? =
        create(username,displayName,hash,false)
    fun findByUsername(username: String): UserWithHash?
    fun findById(id: UUID): User?
    fun usernameTaken(username: String): Boolean
    fun changeAvatar(id: UUID, key: String, jpeg: ByteArray?): User?
    fun photo(key: String): ByteArray?
    fun touch(id: UUID)
    fun ping(): Boolean
}

class PgUserRepository(private val ds: DataSource) : UserRepository {
    internal fun prepareRecovery(user:User, digest:ByteArray) = ds.tx {
        write("""update users set recovery_hash=?,recovery_until=now()+interval '180 days'
            where id=? and not is_guest and auth_version=?""",digest,user.id,user.authVersion)==1
    }

    internal fun resetPassword(name:String,digest:ByteArray,hash:String):UUID? = ds.tx {
        rows("""update users set password_hash=?,auth_version=auth_version+1,recovery_hash=null,recovery_until=null
            where username=? and not is_guest and recovery_hash=? and recovery_until>now() returning id""",
            hash,name,digest) { it.getObject(1,UUID::class.java) }.singleOrNull()
    }


    override fun create(username: String, displayName: String, passwordHash: String?, isGuest: Boolean): User? {
        val id = UUID.randomUUID()
        return try {
            ds.connection.use { c ->
                c.prepareStatement(
                    "insert into users(id, username, display_name, password_hash, is_guest) values (?,?,?,?,?)",
                ).use {
                    it.setObject(1, id); it.setString(2, username); it.setString(3, displayName)
                    it.setString(4, passwordHash); it.setBoolean(5, isGuest)
                    it.executeUpdate()
                }
            }
            User(id, username, displayName, isGuest)
        } catch (e: SQLException) {
            if (e.sqlState == "23505") null else throw e // 23505 = unique_violation
        }
    }

    override fun register(username: String, displayName: String, hash: String, guest: UUID?): User? {
        if (guest == null) return create(username,displayName,hash,false)
        return ds.tx {
            val user=User(UUID.randomUUID(),username,displayName,false)
            val added=write("""insert into users(id,username,display_name,password_hash,is_guest)
                values(?,?,?,?,false) on conflict(username) do nothing""",user.id,username,displayName,hash)
            if (added!=1) return@tx null
            val avatar = rows("select avatar from users where id=? and is_guest for update",guest) { it.getString(1) }.singleOrNull()
            if (avatar != null) {
                // Use a fresh ID so a guest token can never authorize the new account.
                write("update arena_players set user_id=? where user_id=?",user.id,guest)
                if (avatar.isNotEmpty()) {
                    // Move, rather than duplicate, the portrait as the guest account is upgraded.
                    val photo = rows("select avatar_photo from users where id=?",guest) { it.getBytes(1) }.single()
                    write("update users set avatar='',avatar_photo=null where id=?",guest)
                    write("update users set avatar=?,avatar_photo=? where id=?",avatar,photo,user.id)
                    return@tx user.copy(avatar=avatar)
                }
            }
            user
        }
    }

    override fun findByUsername(username: String): UserWithHash? = ds.connection.use { c ->
        c.prepareStatement("select id, username, display_name, is_guest, password_hash, avatar, auth_version from users where username = ?").use { ps ->
            ps.setString(1, username)
            ps.executeQuery().use { rs ->
                if (rs.next()) UserWithHash(
                    User(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getString(6), rs.getInt(7)),
                    rs.getString(5),
                ) else null
            }
        }
    }

    override fun findById(id: UUID): User? = ds.connection.use { c ->
        c.prepareStatement("select id, username, display_name, is_guest, avatar, auth_version from users where id = ?").use { ps ->
            ps.setObject(1, id)
            ps.executeQuery().use { rs ->
                if (rs.next()) User(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getString(5), rs.getInt(6)) else null
            }
        }
    }

    override fun changeAvatar(id: UUID, key: String, jpeg: ByteArray?) = ds.connection.use { c ->
        c.rows("""update users set avatar=?,avatar_photo=? where id=?
            and (banned_until is null or banned_until<=now()) returning username,display_name,is_guest,auth_version""",key,jpeg,id) {
            User(id,it.getString(1),it.getString(2),it.getBoolean(3),key,it.getInt(4))
        }.singleOrNull()
    }

    override fun photo(key: String) = ds.connection.use { c ->
        c.rows("select avatar_photo from users where avatar=? and avatar_photo is not null",key) {
            it.getBytes(1)
        }.singleOrNull()
    }

    override fun usernameTaken(username: String): Boolean = ds.connection.use { c ->
        c.prepareStatement("select 1 from users where username = ?").use { ps ->
            ps.setString(1, username)
            ps.executeQuery().use { it.next() }
        }
    }

    override fun touch(id: UUID) {
        ds.connection.use { c ->
            c.prepareStatement("update users set last_seen_at = now() where id = ?").use { it.setObject(1, id); it.executeUpdate() }
        }
    }

    override fun ping(): Boolean = runCatching {
        ds.connection.use { c -> c.createStatement().use { st -> st.executeQuery("select 1").use { it.next() } } }
    }.getOrDefault(false)
}

/** نسخه‌ی درون‌حافظه برای تست‌ها */
class InMemoryUserRepository : UserRepository {
    private val byName = ConcurrentHashMap<String, UserWithHash>()
    private val byId = ConcurrentHashMap<UUID, User>()

    override fun create(username: String, displayName: String, passwordHash: String?, isGuest: Boolean): User? {
        val user = User(UUID.randomUUID(), username, displayName, isGuest)
        if (byName.putIfAbsent(username, UserWithHash(user, passwordHash)) != null) return null
        byId[user.id] = user
        return user
    }

    private val photos = ConcurrentHashMap<String,ByteArray>()
    @Synchronized override fun changeAvatar(id: UUID, key: String, jpeg: ByteArray?): User? {
        val old = byId[id] ?: return null
        val updated = old.copy(avatar=key)
        photos.remove(old.avatar)
        if (jpeg!=null) photos[key]=jpeg
        byId[id]=updated
        byName[old.username]=byName.getValue(old.username).copy(user=updated)
        return updated
    }
    override fun photo(key: String) = photos[key]
    override fun findByUsername(username: String) = byName[username]
    override fun findById(id: UUID) = byId[id]
    override fun usernameTaken(username: String) = byName.containsKey(username)
    override fun touch(id: UUID) {}
    override fun ping() = true
}
