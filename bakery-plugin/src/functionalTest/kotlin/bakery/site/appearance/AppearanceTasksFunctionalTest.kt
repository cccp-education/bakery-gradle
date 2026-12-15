package bakery.site.appearance

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — `applySiteAppearance` is registered
 * unconditionally; a model without an `appearance` section is a strict no-op.
 */
class AppearanceTasksFunctionalTest {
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

    private fun createProject(model: String) {
        write(
            "settings.gradle.kts",
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "site-appearance-test"
            """.trimIndent(),
        )
        write(
            "build.gradle.kts",
            """
            plugins { id("education.cccp.bakery") }
            """.trimIndent(),
        )
        write("site.model.yml", model)
        write("jbake/templates/contact.thyme", CONTACT)
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--stacktrace")
            .forwardOutput()
            .build()

    private val baseModel =
        """
        schemaVersion: 1
        mode: personal-brand
        identity:
          name: "{{site.name}}"
          host: "{{site.host}}"
          defaultLocale: fr
        i18n:
          mode: baked
          source: fr
          languages: [fr]
        structure:
          bakeRoot: jbake
        templates:
          required: [contact]
        """.trimIndent()

    @Test
    fun `a model without an appearance section is a no-op`() {
        createProject(baseModel)

        val result = run("applySiteAppearance")

        assertThat(result.output).contains("no 'appearance' section")
        assertThat(projectDir.resolve("jbake/templates/contact.thyme").readText()).isEqualTo(CONTACT)
    }

    @Test
    fun `a declared contact legend is applied to the site tree`() {
        createProject(
            baseModel +
                "\n" +
                """
                appearance:
                  labelsRoot: i18n
                  contactLegend:
                    template: contact.thyme
                    catalog: contact-legend-labels.tsv
                    slot: title
                """.trimIndent(),
        )
        write("i18n/contact-legend-labels.tsv", "#title\nfr\t\"Contact\"\n")

        val result = run("applySiteAppearance")

        assertThat(result.output).contains("contactLegend: 1 changed")
        assertThat(projectDir.resolve("jbake/templates/contact.thyme").readText())
            .contains("""<legend class="contact-form-legend">Contact</legend>""")
    }

    private companion object {
        val CONTACT =
            """
            <section id="contact">
              <form id="contact-form" action="/contact" method="post">
                <input name="name">
              </form>
            </section>
            """.trimIndent()
    }
}
