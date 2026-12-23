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
    fun touch(id: UUID)
    fun ping(): Boolean
}

class PgUserRepository(private val ds: DataSource) : UserRepository {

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
            if (rows("select from users where id=? and is_guest for update",guest) { true }.isNotEmpty()) {
                // Use a fresh ID so a guest token can never authorize the new account.
                write("update arena_players set user_id=? where user_id=?",user.id,guest)
            }
            user
        }
    }

    override fun findByUsername(username: String): UserWithHash? = ds.connection.use { c ->
        c.prepareStatement("select id, username, display_name, is_guest, password_hash from users where username = ?").use { ps ->
            ps.setString(1, username)
            ps.executeQuery().use { rs ->
                if (rs.next()) UserWithHash(
                    User(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getBoolean(4)),
                    rs.getString(5),
                ) else null
            }
        }
    }

    override fun findById(id: UUID): User? = ds.connection.use { c ->
        c.prepareStatement("select id, username, display_name, is_guest from users where id = ?").use { ps ->
            ps.setObject(1, id)
            ps.executeQuery().use { rs ->
                if (rs.next()) User(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getBoolean(4)) else null
            }
        }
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

    override fun findByUsername(username: String) = byName[username]
    override fun findById(id: UUID) = byId[id]
    override fun usernameTaken(username: String) = byName.containsKey(username)
    override fun touch(id: UUID) {}
    override fun ping() = true
}
