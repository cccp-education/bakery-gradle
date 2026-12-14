package bakery.i18n.repair

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES / US-9g — the variant maintenance tasks are Gradle entry
 * points: dry-run/repair of the frozen defects and scan/purge of corrupted
 * translations, with the `toc-title` labels as **site data**.
 */
class VariantMaintenanceTasksFunctionalTest {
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
            rootProject.name = "variant-maintenance-test"
            """.trimIndent(),
        )
        write("build.gradle.kts", """plugins { id("education.cccp.bakery") }""")
        write("i18n/toc-title-labels.properties", "fr=Table des matières\nde=Inhaltsverzeichnis\n")
        write("jbake/content/blog/0001.adoc", "= Article\n:toc-title: Table des matières\n\nTexte.\n")
    }

    private fun variant(
        language: String,
        path: String,
        text: String,
    ) {
        write("jbake/i18n/$language/content/$path", text)
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--stacktrace")
            .forwardOutput()
            .build()

    private val defectReport = "build/bakery/variant-defects.txt"

    @Test
    fun `scan is a dry-run and repair is an idempotent no-op on the second pass`() {
        createProject()
        variant(
            "de",
            "blog/0001.adoc",
            "= Artikel\n:jbake-lang: fr\n:toc-title: Table des matières\n\n" +
                "Der Aufruf (Note: Since no French text was provided, there is nothing to translate.) bleibt stabil.\n",
        )
        val target = projectDir.resolve("jbake/i18n/de/content/blog/0001.adoc")
        val before = target.readText()

        val scan = run("scanVariantDefects")

        assertThat(scan.output).contains("to repair (dry-run): 1 article")
        assertThat(target.readText()).isEqualTo(before)
        assertThat(projectDir.resolve(defectReport)).exists()

        run("repairVariantDefects")

        val repaired = target.readText()
        assertThat(repaired).contains(":jbake-lang: de")
        assertThat(repaired).contains(":toc-title: Inhaltsverzeichnis")
        assertThat(repaired).doesNotContain("Since no French text was provided")

        val second = run("repairVariantDefects")

        assertThat(second.output).contains("repaired: 0 article")
        assertThat(target.readText()).isEqualTo(repaired)
    }

    @Test
    fun `a missing toc-title label file fails actionably`() {
        createProject()
        projectDir.resolve("i18n/toc-title-labels.properties").delete()
        variant("de", "blog/0001.adoc", "= Artikel\n:toc-title: Table des matières\n")

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("repairVariantDefects")
                .buildAndFail()

        assertThat(result.output).contains("Missing toc-title labels file")
    }

    @Test
    fun `the language list can be restricted from the command line`() {
        createProject()
        variant("de", "blog/0001.adoc", "= Artikel\n:toc-title: Table des matières\n")
        variant("en", "blog/0001.adoc", "= Article\n:toc-title: Table of Contents\n")

        val result = run("repairVariantDefects", "-PvariantLanguages=de")

        assertThat(result.output).contains("repaired: 1 article")
        assertThat(projectDir.resolve("jbake/i18n/de/content/blog/0001.adoc").readText())
            .contains(":toc-title: Inhaltsverzeichnis")
        assertThat(projectDir.resolve("jbake/i18n/en/content/blog/0001.adoc").readText())
            .contains(":toc-title: Table of Contents")
    }

    @Test
    fun `scan and purge a corrupted article and template`() {
        createProject()
        write("jbake/content/blog/0002.adoc", "._Public cible :_\nDéveloppeurs Kotlin.")
        variant("de", "blog/0002.adoc", "._Zielgruppe :_ ### Gradle Integration JBake can be integrated.")
        write("jbake/templates/menu.thyme", "<span>Accueil</span>")
        variant("de", "../templates/menu.thyme", "<span>(No output)</span>")
        write(
            "jbake/i18n/de/.bakery-block-checksums/content/blog/0002.adoc.checksums",
            "0=abc:TRANSLATED",
        )

        val scan = run("scanCorruptedTranslations")

        assertThat(scan.output).contains("corrupted: 2 path(s)")
        assertThat(projectDir.resolve("build/bakery/corrupted-translations.txt").readText())
            .contains("de article blog/0002.adoc")
            .contains("de template menu.thyme")

        run("purgeCorruptedTranslations")

        assertThat(projectDir.resolve("jbake/i18n/de/.bakery-block-checksums/content/blog/0002.adoc.checksums"))
            .doesNotExist()
        assertThat(projectDir.resolve("jbake/i18n/de/templates/menu.thyme").readText())
            .isEqualTo("<span>Accueil</span>")
    }
}
