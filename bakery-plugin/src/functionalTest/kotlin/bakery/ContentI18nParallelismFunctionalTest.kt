package bakery

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-I18N-22 US-4/US-8 — the CLI can drive the content-migration parallelism.
 *
 * Pilot decision S-044: the ceiling is the number of ports the pool can serve at
 * once — **twenty-five** healthy instances on 11437-11465. Concurrency is across
 * articles; one article is still translated block-by-block, sequentially.
 */
class ContentI18nParallelismFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    @Test
    fun `the CLI accepts the full-pool ceiling`() {
        createSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=content-i18n",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nParallelism=25",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
    }

    @Test
    fun `the CLI accepts the five-provider ceiling`() {
        createSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=content-i18n",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nParallelism=5",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
    }

    @Test
    fun `the CLI accepts a parallelism of two`() {
        createSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=content-i18n",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nParallelism=2",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
    }

    @Test
    fun `the CLI rejects a parallelism above the full pool`() {
        createSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=content-i18n",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nParallelism=26",
                    "--contentI18nDryRun=true",
                ).buildAndFail()

        assertThat(result.output).contains("Parallélisme")
    }

    private fun createSite() {
        // FLAKY-6 — the full-pool build loads the bakery plugin under a reused
        // TestKit daemon; the Gradle default (384 MiB metaspace) is exhausted
        // intermittently. Give the test daemon explicit headroom.
        projectDir.resolve("gradle.properties").writeText(
            """
            org.gradle.jvmargs=-Xmx1g -XX:MaxMetaspaceSize=1g
            """.trimIndent(),
        )
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "cheroliv-parallelism"
            """.trimIndent(),
        )

        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("education.cccp.bakery") }
            bakery { configPath = "site.yml" }
            """.trimIndent(),
        )

        projectDir.resolve("site.yml").writeText(
            """
            bake:
              srcPath: "jbake"
              destDirPath: "bake"
              cname: "cccp.education"
            """.trimIndent(),
        )

        projectDir.resolve("jbake/content/blog/2026").mkdirs()
        projectDir.resolve("jbake/content/blog/2026/0001_post.adoc").writeText(
            """= Titre
:jbake-type: post
:jbake-status: published

Un article.
""",
        )
    }
}
