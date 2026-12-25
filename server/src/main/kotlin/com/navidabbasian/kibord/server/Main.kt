package com.navidabbasian.kibord.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory

fun productionDeps(config: ServerConfig, ds: javax.sql.DataSource): Deps {
    Db.migrate(ds)
    val users = PgUserRepository(ds)
    return Deps(config, users, library = ContentLibrary(ds), dooz = DoozService(PgDoozStore(ds)), arena = ArenaService(ArenaStore(ds),users))
}

fun main() {
    val log = LoggerFactory.getLogger("kibord.server")
    val config = ServerConfig.fromEnv()
    val ds = Db.dataSource(config)
    val deps = productionDeps(config,ds)
    log.info("سرور روی پورت {} بالا می‌آید", config.port)
    val host = if (System.getenv("KIBORD_LOCAL_ARENA") == "true") "127.0.0.1" else "0.0.0.0"
    embeddedServer(Netty, port = config.port, host = host) { module(deps) }.start(wait = true)
}
