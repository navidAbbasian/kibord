package com.navidabbasian.kibord.online

/** The opt-in emulator/USB build has its own app storage and can only reach the local test service. */
internal object Endpoints {
    val api = if (BuildConfig.LOCAL_ARENA) "http://127.0.0.1:18462" else "https://play.filamid.ir"
    val socket = if (BuildConfig.LOCAL_ARENA) "ws://127.0.0.1:18462" else "wss://play.filamid.ir"
}
