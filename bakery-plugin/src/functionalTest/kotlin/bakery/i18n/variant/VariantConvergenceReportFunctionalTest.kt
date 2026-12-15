package bakery.i18n.variant

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 3) — the `reportConvergence` task is a
 * Gradle entry point: it reads the on-disk work state and writes the per-language
 * convergence report (Ink Economy: deterministic, no LLM).
 */
class VariantConvergenceReportFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun write(
        path: String,
        text: String = "",
    ) {
        projectDir.resolve(path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun createProject() {
        write(
            "settings.gradle.kts",
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "variant-convergence-test"
            """.trimIndent(),
        )
        write("build.gradle.kts", """plugins { id("education.cccp.bakery") }""")
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--stacktrace")
            .forwardOutput()
            .build()

    @Test
    fun `the convergence task writes the per-language report`() {
        createProject()
        write("jbake/content/blog/0001.adoc", "= Article\n\nProse.\n")
        write("jbake/i18n/de/content/blog/0001.adoc", "= Artikel\n\nProsa.\n")
        write("jbake/i18n/de/.bakery-block-checksums/content/blog/0001.adoc.checksums", "0=aaa:PENDING\n")

        run("reportConvergence", "-PconvergenceSiteName=example.org")

        val report = projectDir.resolve("build/bakery/convergence-report.adoc")
        assertThat(report).exists()
        assertThat(report.readText()).contains("= Convergence i18n — example.org")
        assertThat(report.readText()).contains("| de | 1 | 1 |")
    }

    @Test
    fun `a clean language reports a converged line`() {
        createProject()
        write("jbake/content/blog/0002.adoc", "= Article\n\nProse.\n")
        write("jbake/i18n/de/content/blog/0002.adoc", "= Artikel\n\nProsa.\n")
        write("jbake/i18n/de/.bakery-block-checksums/content/blog/0002.adoc.checksums", "0=aaa:TRANSLATED\n")

        run("reportConvergence")

        val report = projectDir.resolve("build/bakery/convergence-report.adoc")
        assertThat(report.readText()).contains("| de | 0 | 0 | 0 | OK |")
    }
}
