@file:Suppress("FunctionName")

package bakery

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.text.Charsets.UTF_8

/**
 * S-288 — the default templates must bake once scaffolded.
 *
 * `generateSite` copies the `site` tree verbatim; `bake` then renders every
 * fragment reference. A sibling reference without the `.thyme` suffix makes
 * JBake resolve `templates/<name>` (no extension) and the bake fails on the
 * archive/blog pages. This test walks the whole consumer journey
 * (scaffold → bake) so the regression cannot hide behind the classes-based
 * TestKit classpath.
 */
class ScaffoldBakeFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    @Test
    fun `a scaffolded site bakes with the default templates`() {
        writeProject()

        val scaffold = runner("generateSite")
        assertThat(scaffold.output).contains("BUILD SUCCESSFUL")
        assertThat(projectDir.resolve("site.yml")).exists().isFile
        assertThat(projectDir.resolve("site/templates/footer.thyme")).exists().isFile

        val bake = runner("bake")
        assertThat(bake.output).contains("BUILD SUCCESSFUL")

        val baked = projectDir.resolve("build/bake")
        assertThat(baked.resolve("index.html")).exists().isFile
        assertThat(baked.resolve("blog.html")).exists().isFile

        assertThat(baked.resolve("index.html").readText(UTF_8))
            .contains("preferred-theme")
        assertThat(baked.resolve("blog.html").readText(UTF_8))
            .contains("bg-light-theme")
    }

    private fun runner(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .build()

    private fun writeProject() {
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement.repositories.gradlePluginPortal()
            rootProject.name = "scaffold-bake-test"
            """.trimIndent(),
            UTF_8,
        )
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("education.cccp.bakery") }
            bakery {
                configPath = file("site.yml").absolutePath
            }
            """.trimIndent() + "\n",
            UTF_8,
        )
    }
}
