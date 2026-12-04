plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    `java-test-fixtures`
}

/**
 * موتور بازی‌ها — Kotlin خالص، بدون اندروید و Compose.
 *
 * هم اپ (ربات، بازی آفلاین/شبکه‌ی محلی) و هم سرور آنلاین از همین ماژول استفاده می‌کنند؛
 * پس هیچ‌چیز اندرویدی نباید به اینجا نشت کند. پکیج‌ها همان پکیج‌های قدیمی‌اند
 * تا ایمپورت‌های اپ دست نخورد.
 */
kotlin {
    jvmToolchain(17)
}

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
