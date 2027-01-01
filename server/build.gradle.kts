import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

/**
 * سرور بخش آنلاین «کی برد؟» — Ktor + Postgres.
 * موتور بازی‌ها از :engine می‌آید (همان قوانینی که اپ دارد)، پس سرور تنها داور بازی است.
 */
kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("com.navidabbasian.kibord.server.MainKt")
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":protocol"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.server.websockets)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.logback.classic)
    implementation(libs.hikari)
    implementation(libs.postgresql)

    testImplementation(libs.junit)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.ktor.client.websockets)
}

val androidBuild = rootProject.file("app/build.gradle.kts")
tasks.processResources {
    inputs.file(androidBuild)
    // Stamp the packaged worker from the entire assembled web tree, including Android assets.
    doLast {
        val root = destinationDir.resolve("web")
        val worker = root.resolve("sw.js")
        // The copy task can reuse an existing output on incremental builds.
        val declaration = Regex("const version='kibord-shell-[a-f0-9]+'")
        val template = worker.readText()
        check(declaration.findAll(template).count() == 1) { "Missing unique web cache version" }
        val normalized = template.replace(declaration, "const version='kibord-shell-0'")
        worker.writeText(normalized)
        // Embed the loaded release in the module itself, even when served offline.
        val android = androidBuild.readText()
        val name = Regex("""(?m)^\s*versionName\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)" """.trimEnd()).find(android)!!.groupValues[1]
        val code = Regex("""(?m)^\s*versionCode\s*=\s*(\d+)""").find(android)!!.groupValues[1]
        val entry = root.resolve("app.js")
        val marker = Regex("const webRelease='[0-9.]+', androidCode='[0-9]+', webBuild='[a-f0-9]+'")
        val js = entry.readText()
        check(marker.findAll(js).count()==1) { "Missing unique release marker" }
        val module = js.replace(marker,"const webRelease='$name', androidCode='$code', webBuild='0'")
        entry.writeText(module)
        val hash = MessageDigest.getInstance("SHA-256")
        root.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(root).invariantSeparatorsPath }.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            hash.update("$relative\u0000${file.length()}\u0000".toByteArray())
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(32768)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    hash.update(buffer,0,count)
                }
            }
        }
        val stamp = hash.digest().take(10).joinToString("") { "%02x".format(it) }
        entry.writeText(module.replace("webBuild='0'","webBuild='$stamp'"))
        destinationDir.resolve("kibord-release.properties").writeText("name=$name\ncode=$code\nweb=$stamp\n")
        worker.writeText(normalized.replace(declaration, "const version='kibord-shell-$stamp'"))
    }
    from(rootProject.file("app/src/main/res/raw")) {
        include("*.ogg","*.wav","*.mp3")
        into("web/audio")
    }
    from(rootProject.file("app/src/main/res")) {
        include("drawable-nodpi/banner_retro_*.webp", "drawable-nodpi/banner_classic_*.webp", "drawable-nodpi/banner_clay_*.webp", "drawable-nodpi/banner_comic_*.webp", "drawable-nodpi/theme_*.webp")
        include("drawable-nodpi/card_faces.png", "drawable-nodpi/banner_shuffle.webp", "drawable-nodpi/banner_dooz.webp", "drawable-nodpi/banner_backgammon.webp", "drawable-nodpi/banner_ludo.webp", "drawable-nodpi/banner_dor.webp", "drawable-nodpi/banner_esm_famil_sorati.webp", "drawable-nodpi/banner_esm_ramz.webp", "drawable-nodpi/banner_forehead.webp", "drawable-nodpi/banner_gandegoo.webp", "drawable-nodpi/banner_kalamz.webp", "drawable-nodpi/banner_sedasazi.webp", "drawable-nodpi/banner_taboo.webp", "drawable-nodpi/banner_who_am_i.webp", "drawable-nodpi/banner_esm_famil.webp", "drawable-nodpi/banner_mafia.webp", "drawable-nodpi/banner_spy.webp", "drawable-nodpi/banner_nofoozi.webp", "drawable-nodpi/banner_uno.webp", "drawable-nodpi/banner_hokm.webp", "drawable-nodpi/banner_shelem.webp", "drawable-nodpi/banner_khaj.webp", "drawable-nodpi/banner_haft.webp", "drawable-nodpi/banner_jarime.webp", "drawable-nodpi/avatar_*.webp", "font/vazirmatn_regular.ttf", "font/vazirmatn_extrabold.ttf")
        eachFile { path = "web/$name" }
    }
    from(rootProject.file("app/src/main/assets")) {
        include("*.json")
        into("banks")
    }
    from(rootProject.file("app/src/main/assets")) {
        include("esmfamil.json","esmfamilsorati.json","esmramz.json","forehead.json","gandegoo.json","kalamz.json","nofoozi.json","sedasazi.json","spy.json","taboo.json","whoami.json","words.json")
        into("web/banks")
    }
}
