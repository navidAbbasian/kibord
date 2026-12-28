package com.navidabbasian.kibord.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory
import io.ktor.server.routing.*
import io.ktor.server.response.respondText

fun productionDeps(config: ServerConfig, ds: javax.sql.DataSource): Deps {
    Db.migrate(ds)
    val users = PgUserRepository(ds)
    val epoch=java.util.UUID.randomUUID()
    ds.tx { write("insert into arena_epoch(id) values(?) on conflict(singleton) do update set id=excluded.id",epoch) }
    val check = runCatching { verifyRollout(ds) }.getOrElse {
        LoggerFactory.getLogger("kibord.server").warn("Rollout check unavailable", it)
        "unavailable"
    }
    return Deps(config, users, rolloutCheck = check, library = ContentLibrary(ds), dooz = DoozService(PgDoozStore(ds)), arena = ArenaService(ArenaStore(ds,epoch),users).apply { restore() })
}

fun main() {
    val log = LoggerFactory.getLogger("kibord.server")
    val host = if (System.getenv("KIBORD_LOCAL_ARENA") == "true") "127.0.0.1" else "0.0.0.0"
    if(System.getenv("KIBORD_ROLE")=="web"){
        embeddedServer(Netty,port=System.getenv("PORT")?.toIntOrNull() ?: 8080,host=host){
            routing {
                staticShell()
                get("/health"){call.respondText("web")}
            }
        }.start(wait=true)
        return
    }
    val config = ServerConfig.fromEnv()
    val ds = Db.dataSource(config)
    ds.use {
        // Keep a dedicated session for the single queue owner. Never return a locked session to the pool.
        java.sql.DriverManager.getConnection(config.dbUrl,config.dbUser,config.dbPassword).use { lease ->
            val standby = System.getenv("KIBORD_STANDBY") == "true"
            while (!lease.rows("select pg_try_advisory_lock(727275)") { it.getBoolean(1) }.single()) {
                check(standby) { "یک سرور میز از قبل فعال است" }
                // Do not open the listener or migrate until this instance owns the queue.
                Thread.sleep(1000)
            }
            val deps = productionDeps(config,ds)
            log.info("سرور روی پورت {} بالا می‌آید", config.port)
            try {
                val engine = embeddedServer(Netty, port = config.port, host = host) { module(deps) }
                val watchdog = kotlin.concurrent.thread(name = "arena-lease", isDaemon = true) {
                    while (!Thread.currentThread().isInterrupted) {
                        try {
                            Thread.sleep(1000)
                        } catch (_: InterruptedException) {
                            return@thread
                        }
                        if (!runCatching { lease.isValid(3) }.getOrDefault(false)) {
                            log.error("Arena lease lost, closing listener")
                            engine.stop(0, 3000)
                            return@thread
                        }
                    }
                }
                try {
                    engine.start(wait = true)
                } finally {
                    watchdog.interrupt()
                }
            } finally {
                // Netty can release the waiting thread before ApplicationStopping runs.
                // Flush under the same monitor while the lease and pool are still open.
                deps.arena?.shutdown()
            }
        }
    }
}
