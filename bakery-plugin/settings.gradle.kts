@file:Suppress("UnstableApiUsage")

import java.io.File

pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        gradlePluginPortal()
        google()
    }
    // CNV-HYG-3 — source substitution for the `education.cccp.build.*` conventions
    // (`education.cccp.build.hygiene` is not in the published 0.0.61 artefact yet).
    // Declared inside `pluginManagement` so the settings plugin and every
    // convention plugin resolve from the source tree, not the published jar.
    val conventionsSourceCandidates =
        listOf(
            File(settingsDir, ".deps/conventions-gradle/conventions-plugin"),
            File(settingsDir, "../.deps/conventions-gradle/conventions-plugin"),
            File(settingsDir, "../conventions-gradle/conventions-plugin"),
            File(settingsDir, "../../conventions-gradle/conventions-plugin"),
        )
    val conventionsSource =
        conventionsSourceCandidates.firstOrNull { dir ->
            dir.isDirectory && dir.resolve("settings.gradle.kts").isFile && dir.resolve("build.gradle.kts").isFile
        }
    if (conventionsSource != null) {
        includeBuild(conventionsSource.absolutePath)
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    // CNV-20.6 / CNV-21-4 / CNV-25 — channel, repositories, workspace catalogue
    // `ws`, JitPack shim and Central Portal (nmcp) settings are supplied by the
    // shared settings plugin (data below).
    id("education.cccp.build.workspace") version "0.0.63"
}

// MEM-CAT-3 — single data source in `gradle.properties` (`workspaceCatalogVersion` /
// `workspaceBomVersion`). The channel projection lives in the settings plugin.
val workspaceCatalogVersion: String =
    providers.gradleProperty("workspaceCatalogVersion").orNull?.takeIf { it.isNotBlank() }
        ?: error("workspaceCatalogVersion is missing from gradle.properties")

workspaceConventions {
    catalogVersion = workspaceCatalogVersion.removePrefix("v")
    jitpackCatalogVersion = workspaceCatalogVersion
    jitpackConventionsVersion = "0.0.19"
    projectName = "bakery-plugin"
    useMavenLocal = true
    extraRepository(name = "Google", url = "https://dl.google.com/dl/android/maven2/", kind = "maven")
    // CNV-21-6 v2.1 — node-gradle adds its Ivy repo at project level; PREFER_SETTINGS
    // ignores it, so the layout data is declared here (handled by the settings plugin).
    extraRepository(
        name = "Node.js",
        url = "https://nodejs.org/dist/",
        kind = "ivy",
        artifactPattern = "v[revision]/[artifact](-v[revision]-[classifier]).[ext]",
        metadataSourcesArtifact = true,
        includeModule = "org.nodejs:node",
    )
}
