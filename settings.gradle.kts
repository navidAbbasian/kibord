pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "KiBord"
include(":app")
include(":engine")
include(":protocol")
include(":online")
include(":server")

// Both modules and the SDK-free Docker build use the same release metadata.
// CI exports the tag explicitly. A checkout without Git uses the published baseline.
val baseline = providers.fileContents(layout.settingsDirectory.file("gradle/release.txt")).asText.get().trim()
val exactTag = providers.environmentVariable("KIBORD_RELEASE_TAG").orNull
    ?: if (file(".git").exists()) providers.exec {
        commandLine("git", "tag", "--points-at", "HEAD", "--sort=-version:refname")
    }.standardOutput.asText.get().lineSequence().firstOrNull { it.matches(Regex("""v?\d+\.\d+\.\d+""")) } else null
val releaseName = exactTag?.removePrefix("v") ?: baseline
fun releaseCode(value: String): Int {
    require(value.matches(Regex("""[1-9][0-9]{0,3}(\.(0|[1-9][0-9]{0,2})){2}"""))) {
        "Expected a release tag like 1.7.10 or v1.7.10, got $value"
    }
    val (major, minor, patch) = value.split('.').map(String::toInt)
    require(major <= 2099)
    return major * 1_000_000 + minor * 1_000 + patch
}
val releaseNumber = releaseCode(releaseName)
require(releaseNumber >= releaseCode(baseline)) { "Release $releaseName predates $baseline" }
gradle.extensions.extraProperties["kibordName"] = releaseName
gradle.extensions.extraProperties["kibordCode"] = releaseNumber
