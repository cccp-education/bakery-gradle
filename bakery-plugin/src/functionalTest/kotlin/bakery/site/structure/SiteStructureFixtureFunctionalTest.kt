package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-5 — the `personal-brand` structure is not only
 * contract-valid: it bakes. The test copies the shipped resource into a fresh
 * project, verifies its model, then runs the JBake bake.
 */
class SiteStructureFixtureFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun copyResourceToProject() {
        val source = File(javaClass.getResource("/site-personal-brand")!!.toURI())
        source.listFiles().orEmpty().forEach { child ->
            child.copyRecursively(projectDir.resolve(child.name), overwrite = true)
        }
    }

    private fun write(
        path: String,
        text: String,
    ) {
        projectDir.resolve(path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    @Test
    fun `the personal-brand fixture verifies and bakes`() {
        copyResourceToProject()
        write(
            "settings.gradle.kts",
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "personal-brand-fixture"
            """.trimIndent(),
        )
        write(
            "build.gradle.kts",
            """
            plugins { id("education.cccp.bakery") }
            bakery { configPath = "site.yml" }
            """.trimIndent(),
        )
        write(
            "site.yml",
            """
            bake:
              srcPath: .
              destDirPath: bake
            """.trimIndent(),
        )

        val verify =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("verifySiteStructure", "--stacktrace")
                .forwardOutput()
                .build()
        assertThat(verify.output).contains("BUILD SUCCESSFUL")

        val bake =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("bake", "--stacktrace")
                .forwardOutput()
                .build()

        assertThat(bake.output).contains("BUILD SUCCESSFUL")
        val index = projectDir.resolve("build/bake/index.html")
        assertThat(index).exists()
        assertThat(index.readText()).contains("Personal Brand")
    }
}
