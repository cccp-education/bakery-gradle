package bakery.site.deploy

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Exercises the two deployed-site tasks (SS-7-6/SS-7-7) end to end: the no-op
 * model (strict backward compatibility), the failing gate (a deployment policy
 * over an empty tree) and the report writer. The audit mechanics themselves are
 * covered by [DeployedSiteAuditTest]; this test covers the Gradle task surface
 * and the data → gate mapping.
 */
class DeployTasksCoverageTest {
    @TempDir
    lateinit var tmp: File

    @Test
    fun `verifyDeployedSite is a strict no-op without a deployment section`() {
        val project = projectWith(model(withDeployment = false))
        val task = project.tasks.register("verifyDeployedSite", VerifyDeployedSiteTask::class.java).get()
        task.siteRoot.set(project.layout.projectDirectory)
        task.modelFile.set(project.layout.projectDirectory.file("site.model.yml"))

        task.verify()
    }

    @Test
    fun `verifyDeployedSite fails on a deployment policy over an empty tree`() {
        val project = projectWith(model(withDeployment = true))
        val task = project.tasks.register("verifyDeployedSite", VerifyDeployedSiteTask::class.java).get()
        task.siteRoot.set(project.layout.projectDirectory)
        task.modelFile.set(project.layout.projectDirectory.file("site.model.yml"))

        assertThatThrownBy { task.verify() }.isInstanceOf(GradleException::class.java)
    }

    @Test
    fun `verifyDeployedSite reports a missing model`() {
        val project = ProjectBuilder.builder().withProjectDir(tmp).build()
        val task = project.tasks.register("verifyDeployedSite", VerifyDeployedSiteTask::class.java).get()
        task.siteRoot.set(project.layout.projectDirectory)
        task.modelFile.set(project.layout.projectDirectory.file("missing.yml"))

        assertThatThrownBy { task.verify() }.isInstanceOf(GradleException::class.java)
    }

    @Test
    fun `reportDeployedSite writes its reports and the opt-in baseline`() {
        val project = projectWith(model(withDeployment = true))
        val task = project.tasks.register("reportDeployedSite", ReportDeployedSiteTask::class.java).get()
        task.siteRoot.set(project.layout.projectDirectory)
        task.modelFile.set(project.layout.projectDirectory.file("site.model.yml"))
        task.outputDir.set(project.layout.projectDirectory.dir("build/report"))
        task.writeBaseline.set(true)

        task.report()

        assertThat(File(tmp, "build/report/artifact-integrity.adoc")).exists()
        assertThat(File(tmp, "build/report/translation-tree.adoc")).exists()
    }

    @Test
    fun `reportDeployedSite is a strict no-op without a deployment section`() {
        val project = projectWith(model(withDeployment = false))
        val task = project.tasks.register("reportDeployedSite", ReportDeployedSiteTask::class.java).get()
        task.siteRoot.set(project.layout.projectDirectory)
        task.modelFile.set(project.layout.projectDirectory.file("site.model.yml"))
        task.outputDir.set(project.layout.projectDirectory.dir("build/report"))
        task.writeBaseline.set(false)

        task.report()

        assertThat(File(tmp, "build/report")).doesNotExist()
    }

    private fun projectWith(model: String) =
        ProjectBuilder
            .builder()
            .withProjectDir(tmp)
            .build()
            .also { File(tmp, "site.model.yml").writeText(model) }

    private fun model(withDeployment: Boolean): String =
        buildString {
            appendLine("schemaVersion: 1")
            appendLine("mode: personal-brand")
            appendLine("identity:")
            appendLine("  name: Example")
            appendLine("  host: https://example.test")
            appendLine("  defaultLocale: en")
            appendLine("i18n:")
            appendLine("  mode: baked")
            appendLine("  source: en")
            appendLine("  languages: [en, fr]")
            appendLine("structure:")
            appendLine("  bakeRoot: jbake")
            appendLine("  content: content")
            appendLine("  templates: templates")
            appendLine("  assets: assets")
            appendLine("  i18n: i18n")
            appendLine("  maquette: maquette")
            appendLine("templates:")
            appendLine("  required: [index, page, header]")
            appendLine("  fragments: []")
            if (withDeployment) {
                appendLine("deployment:")
                appendLine("  footerMarker: site-footer")
            }
        }
}
