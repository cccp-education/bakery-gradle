package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-6 — `generateSite -Pstructure=personal-brand` is a
 * deterministic scaffold: it copies the data-free resource, writes a `site.yml`
 * pointing at it, verifies the model and bakes the site.
 */
class SiteStructureGenerateFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun write(
        path: String,
        text: String,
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
            rootProject.name = "generate-structure-test"
            """.trimIndent(),
        )
        write(
            "build.gradle.kts",
            """
            plugins { id("education.cccp.bakery") }
            bakery { configPath = "site.yml" }
            """.trimIndent(),
        )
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
    fun `generate personal-brand then verify and bake`() {
        createProject()

        run("generateSite", "-Pstructure=personal-brand")

        val structure = projectDir.resolve("site-personal-brand")
        assertThat(structure.resolve("site.model.yml")).exists()
        assertThat(structure.resolve("jbake.properties")).exists()
        assertThat(projectDir.resolve("site.yml").readText())
            .contains("srcPath:")
            .contains("site-personal-brand")

        run("verifySiteStructure", "-PsiteStructureRoot=site-personal-brand")

        run("bake")

        val index = projectDir.resolve("build/bake/index.html")
        assertThat(index).exists()
        assertThat(index.readText()).contains("Personal Brand")
    }

    @Test
    fun `generate software-lib then verify and bake`() {
        createProject()

        run("generateSite", "-Pstructure=software-lib")

        val structure = projectDir.resolve("site-software-lib")
        assertThat(structure.resolve("site.model.yml")).exists()
        assertThat(structure.resolve("jbake.properties")).exists()

        run("verifySiteStructure", "-PsiteStructureRoot=site-software-lib")

        run("bake")

        val index = projectDir.resolve("build/bake/index.html")
        assertThat(index).exists()
        assertThat(index.readText()).contains("Software Library")
    }

    @Test
    fun `an unknown structure fails actionably`() {
        createProject()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("generateSite", "-Pstructure=unknown")
                .buildAndFail()

        assertThat(result.output).contains("Unknown site structure 'unknown'")
    }
}
