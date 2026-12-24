import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.navidabbasian.kibord.online"
    compileSdk = 36
    buildFeatures { buildConfig = true }
    defaultConfig {
        minSdk = 21
        buildConfigField("boolean","LOCAL_ARENA","false")
    }
    buildTypes.getByName("debug") {
        if (providers.gradleProperty("kibordLocalArena").orNull=="true") {
            buildConfigField("boolean","LOCAL_ARENA","true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
}

dependencies {
    api(project(":protocol"))
    api(libs.lifecycle.viewmodel.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    // سرور برای تست انتها به انتها فقط در فرایند تست اجرا می‌شود.
    testImplementation(project(":server"))
    testImplementation(libs.ktor.server.core)
    testImplementation(libs.ktor.server.netty)
    testImplementation(libs.junit)
    testImplementation(libs.hikari)
    testImplementation(libs.kotlinx.coroutines.test)
}
