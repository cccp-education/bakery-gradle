package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-5 — the Gradle entry points are registered
 * unconditionally (no `site.yml`) and enforce the contract.
 */
class SiteStructureTasksFunctionalTest {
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
            rootProject.name = "site-structure-test"
            """.trimIndent(),
        )
        write(
            "build.gradle.kts",
            """
            plugins { id("education.cccp.bakery") }
            """.trimIndent(),
        )
        listOf("index", "page", "header", "menu", "footer").forEach {
            write("templates/$it.thyme", "<html/>")
        }
        write("content/about.adoc", "= About")
        write("assets/css/styles.css", "")
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments, "--stacktrace")
            .forwardOutput()
            .build()

    private val modelPath = "build/bakery/site-structure/site.model.yml"

    @Test
    fun `capture then verify a minimal blog`() {
        createProject()

        run("captureSiteStructure", "--mode=blog")

        val model = projectDir.resolve(modelPath)
        assertThat(model).exists()
        assertThat(model.readText()).contains("mode: blog")

        val result = run("verifySiteStructure", "-PsiteStructureModel=$modelPath")

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(result.output).contains("verifySiteStructure] OK")
    }

    @Test
    fun `verify fails when a declared template disappears`() {
        createProject()
        run("captureSiteStructure", "--mode=blog")
        projectDir.resolve("templates/page.thyme").delete()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("verifySiteStructure", "-PsiteStructureModel=$modelPath")
                .buildAndFail()

        assertThat(result.output).contains("Site structure verification failed")
        assertThat(result.output).contains("templates: 'page'")
    }
}
