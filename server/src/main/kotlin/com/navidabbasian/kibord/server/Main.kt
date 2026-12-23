package com.navidabbasian.kibord.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory

fun main() {
    val log = LoggerFactory.getLogger("kibord.server")
    val config = ServerConfig.fromEnv()
    val ds = Db.dataSource(config)
    Db.migrate(ds)
    val deps = Deps(config, PgUserRepository(ds), dooz = DoozService(PgDoozStore(ds)))
    log.info("سرور روی پورت {} بالا می‌آید", config.port)
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") { module(deps) }.start(wait = true)
}
