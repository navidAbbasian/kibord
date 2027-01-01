import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.navidabbasian.kibord"
    compileSdk = 36

    // هشدارهای فعلی در baseline ثبت شده‌اند؛ هر هشدار یا خطای تازه CI را قرمز می‌کند
    lint {
        baseline = file("lint-baseline.xml")
        warningsAsErrors = true
        abortOnError = true
        // بررسی‌های وابسته به زمان/شبکه (نسخه‌ی تازه‌ی کتابخانه) نباید CI را بی‌دلیل قرمز کنند؛
        // به‌روزرسانی وابستگی‌ها کارِ جداگانه و آگاهانه است
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    defaultConfig {
        applicationId = "com.navidabbasian.kibord"
        minSdk = 21
        targetSdk = 36
        versionCode = gradle.extensions.extraProperties["kibordCode"] as Int
        versionName = gradle.extensions.extraProperties["kibordName"] as String

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // امضای ریلیز: اول متغیرهای محیطی (CI)، بعد فایل keystore.properties در ریشه پروژه (بیلد محلی)
    val keystorePropsFile = rootProject.file("keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
    }
    val hasReleaseKey = System.getenv("KIBORD_KEYSTORE_PATH") != null || keystorePropsFile.exists()

    signingConfigs {
        create("release") {
            val envPath = System.getenv("KIBORD_KEYSTORE_PATH")
            if (envPath != null) {
                storeFile = file(envPath)
                storePassword = System.getenv("KIBORD_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KIBORD_KEY_ALIAS")
                keyPassword = System.getenv("KIBORD_KEY_PASSWORD")
            } else if (keystorePropsFile.exists()) {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    if (providers.gradleProperty("kibordLocalArena").orNull=="true") {
        buildTypes.getByName("debug") { applicationIdSuffix = ".local" }
        sourceSets.getByName("debug") {
            manifest.srcFile("src/localArena/AndroidManifest.xml")
            res.srcDir("src/localArena/res")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Robolectric: Application و سرویس‌های سیستمی واقعی‌نما برای تست NetSession
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":online"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    // قبلاً از طریق Supabase/Ktor می‌آمد؛ حالا صریح اعلام می‌شود تا نسخه‌اش ثابت بماند
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.splashscreen)
    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":engine")))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}

// Bundle the same peer protocol as the web client, including for offline invitations.
val sharedLanAssets = layout.buildDirectory.dir("generated/lanAssets")
val bundleLan by tasks.registering(Sync::class) {
    from(rootProject.file("server/src/main/resources/web")) {
        include("lan.js","nearby.js","offline.js","cards.js","boards.js","party.js","feel.js",
            "app.css","parity.css","action_faces.png")
    }
    into(sharedLanAssets.map { it.dir("nf") })
}
android.sourceSets.getByName("main").assets.srcDir(sharedLanAssets)
tasks.named("preBuild").configure { dependsOn(bundleLan) }
