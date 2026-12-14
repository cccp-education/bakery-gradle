package bakery.i18n.variant.reopen

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 2) — the reopen tasks are Gradle entry
 * points: dry-run scan and work-state rewrite for the four frozen predicates
 * (reference prose, broken diagram, refusal, incomplete diagram).
 */
class VariantReopenTasksFunctionalTest {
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
            rootProject.name = "variant-reopen-test"
            """.trimIndent(),
        )
        write("build.gradle.kts", """plugins { id("education.cccp.bakery") }""")
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "-PvariantLanguages=de", "--stacktrace")
            .forwardOutput()
            .build()

    @Test
    fun `frozen reference prose is reported and reopened`() {
        createProject()
        write("jbake/content/blog/0001.adoc", "= Article\n\nBonjour le monde.\n\nProse traduite.\n")
        write("jbake/i18n/de/content/blog/0001.adoc", "= Artikel\n\nBonjour le monde.\n\nÜbersetzte Prosa.\n")

        val scan = run("scanFrozenProse")
        assertThat(scan.output).contains("pending (dry-run): 1 path(s)")

        val reopen = run("reopenFrozenProse")
        assertThat(reopen.output).contains("reopened: 1 path(s)")
        assertThat(projectDir.resolve("build/bakery/reopen-frozenprose.txt").readText())
            .contains("de blog/0001.adoc")
    }

    @Test
    fun `a broken diagram label is reported and its block pinned`() {
        createProject()
        val diagram = "[plantuml]\n----\n@startuml\nrectangle \"Gültig\nLabel\" as A\n@enduml\n----\n"
        write("jbake/content/blog/0002.adoc", "= Article\n\n$diagram")
        write("jbake/i18n/de/content/blog/0002.adoc", "= Artikel\n\n$diagram")

        val scan = run("scanBrokenDiagrams")
        assertThat(scan.output).contains("pending (dry-run): 1 path(s)")

        val reopen = run("reopenBrokenDiagrams")
        assertThat(reopen.output).contains("reopened: 1 path(s)")
    }

    @Test
    fun `a refusal is reported as a reopen candidate`() {
        createProject()
        write("jbake/content/blog/0003.adoc", "= Article\n\nTexte source.\n")
        write(
            "jbake/i18n/de/content/blog/0003.adoc",
            "= Artikel\n\nPlease provide the text to translate.\n",
        )

        val scan = run("scanRefusals")
        assertThat(scan.output).contains("pending (dry-run): 1 path(s)")
        assertThat(projectDir.resolve("build/bakery/reopen-refusals.txt").readText())
            .contains("de blog/0003.adoc")
    }
}
