@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        gradlePluginPortal()
        google()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    id("com.gradleup.nmcp.settings").version("1.5.0")
    // CNV-20.6 / CNV-21-4 — channel, repositories, workspace catalogue `ws` and
    // JitPack shim are supplied by the shared settings plugin (data below).
    id("education.cccp.build.workspace") version "0.0.59"
}

val globalProps =
    java.util.Properties().also {
        val globalFile = file(System.getProperty("user.home") + "/.gradle/gradle.properties")
        if (globalFile.exists()) it.load(globalFile.inputStream())
    }

nmcpSettings {
    centralPortal {
        username = globalProps.getProperty("ossrhUsername") ?: ""
        password = globalProps.getProperty("ossrhPassword") ?: ""
        publishingType = "AUTOMATIC"
    }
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
