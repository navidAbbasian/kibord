package com.navidabbasian.kibord.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.slf4j.LoggerFactory
import javax.sql.DataSource

object Db {
    private val log = LoggerFactory.getLogger(Db::class.java)

    /** مخزن اتصال کوچک: سرور کم‌بار است و رم مشترک با سایت دیگری داریم */
    fun dataSource(config: ServerConfig): HikariDataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.dbUrl
            username = config.dbUser
            password = config.dbPassword
            maximumPoolSize = 8
            minimumIdle = 1
            connectionTimeout = 10_000
            poolName = "kibord"
        },
    )

    /** فایل‌های مهاجرت به ترتیب و فقط یک بار اجرا می‌شوند؛ قفل مشورتی از اجرای هم‌زمان دو نمونه جلوگیری می‌کند. */
    private val MIGRATIONS = listOf("V1__users.sql", "V2__dooz.sql", "V3__arena.sql", "V4__profile_avatars.sql", "V5__bank_proposals.sql")

    fun migrate(ds: DataSource) {
        ds.connection.use { c ->
            c.autoCommit = false
            c.createStatement().use { st ->
                st.execute("select pg_advisory_xact_lock(727274)")
                st.execute("create table if not exists schema_migrations (version text primary key, applied_at timestamptz not null default now())")
            }
            val done = c.createStatement().use { st ->
                st.executeQuery("select version from schema_migrations").use { rs ->
                    buildSet { while (rs.next()) add(rs.getString(1)) }
                }
            }
            for (name in MIGRATIONS) {
                if (name in done) continue
                val sql = Db::class.java.getResourceAsStream("/db/migration/$name")?.readBytes()?.toString(Charsets.UTF_8)
                    ?: error("فایل مهاجرت پیدا نشد: $name")
                log.info("اجرای مهاجرت {}", name)
                c.createStatement().use { it.execute(sql) }
                c.prepareStatement("insert into schema_migrations(version) values (?)").use {
                    it.setString(1, name); it.executeUpdate()
                }
            }
            c.commit()
        }
    }
}
