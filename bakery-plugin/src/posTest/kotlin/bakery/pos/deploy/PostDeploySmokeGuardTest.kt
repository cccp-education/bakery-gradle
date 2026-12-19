package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the post-deploy smoke guard (EPIC T-DEPLOY-404, US-3).
 *
 * On 2026-10-01 the concurrent producer `cheroliv/training-catalogue` force-pushed
 * the shared Pages repository `pages-content/trainings` and dropped the `CNAME`,
 * detaching `talaria.school` (404). The regression was **discovered two days later**
 * — the deploy workflow was green because it never verified what the live domain
 * actually served. This guard locks a post-deploy smoke step in
 * `deploy-talaria.yml` so any future clobber fails the workflow at the commit that
 * causes it, instead of surfacing days later as an unexplained 404.
 *
 * Same family as `CiContractGuard` (S-085): the fix is systematic where the debt
 * stays invisible — the CI contract itself.
 */
class PostDeploySmokeGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria deploy workflow`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = PostDeploySmokeGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Deploy smoke violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-smoke-${System.nanoTime()}")

        val result = PostDeploySmokeGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `verify reports a missing deploy workflow`() {
        val project = officeTree(workflow = null)

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.MISSING_WORKFLOW)
    }

    @Test
    fun `verify reports a deploy workflow without a post-deploy smoke step`() {
        val project = officeTree(workflow = workflowWithoutSmoke())

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.MISSING_SMOKE_STEP)
    }

    @Test
    fun `verify reports a smoke step that does not reach the canonical host`() {
        val project = officeTree(workflow = workflowWithSmoke(host = "https://example.com/"))

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.WRONG_SMOKE_HOST)
    }

    @Test
    fun `verify reports a smoke step that does not assert the served content`() {
        val project = officeTree(workflow = workflowWithSmoke(marker = null))

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.MISSING_SMOKE_MARKER)
    }

    @Test
    fun `verify reports a smoke step that never fails the workflow`() {
        val project = officeTree(workflow = workflowWithSmoke(failOnMismatch = false))

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(PostDeploySmokeGuard.MISSING_SMOKE_FAILURE)
    }

    @Test
    fun `verify accepts a compliant deploy workflow with a post-deploy smoke step`() {
        val project = officeTree(workflow = workflowWithSmoke())

        val result = PostDeploySmokeGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("A compliant deploy workflow must pass: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    /**
     * A minimal office tree: `<root>/sites/talaria.school` is the project dir the
     * guard is given, `<root>/sites/talaria.school/site.yml.example` carries the
     * canonical host, and `<root>/.github/workflows/deploy-talaria.yml` is the
     * workflow it audits.
     */
    private fun officeTree(workflow: String?): File {
        val root = File(System.getProperty("java.io.tmpdir"), "talaria-smoke-test-${System.nanoTime()}")
        val project = File(root, "sites/talaria.school")
        project.mkdirs()
        project.resolve(PostDeploySmokeGuard.EXAMPLE_FILE).writeText(
            """
            bake:
              cname: "talaria.school"
            pushPage:
              repo:
                repository: "https://github.com/pages-content/trainings.git"
            """.trimIndent(),
        )
        if (workflow != null) {
            val file = File(root, PosSiteData.posSpec().workflows.deploy)
            file.parentFile.mkdirs()
            file.writeText(workflow)
        }
        return project
    }

    private fun workflowWithoutSmoke(): String =
        buildString {
            appendLine("name: Déployer talaria")
            appendLine()
            appendLine("jobs:")
            appendLine("  deploy:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - name: Publier talaria")
            appendLine("        run: ./gradlew -s publishSite -PsiteName=talaria.school")
            appendLine("      - name: Mark site deployed")
            appendLine("        uses: ./.github/actions/mark-site-deployed")
        }

    private fun workflowWithSmoke(
        host: String = "https://talaria.school/",
        marker: String? = "site-header",
        failOnMismatch: Boolean = true,
    ): String =
        buildString {
            appendLine("name: Déployer talaria")
            appendLine()
            appendLine("jobs:")
            appendLine("  deploy:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - name: Publier talaria")
            appendLine("        run: ./gradlew -s publishSite -PsiteName=talaria.school")
            appendLine("      - name: Smoke check the live site")
            appendLine("        shell: bash")
            appendLine("        run: |")
            appendLine("          body=\$(curl -sSf \"$host\")")
            if (marker != null) {
                appendLine("          echo \"\$body\" | grep -q \"$marker\"")
            }
            if (failOnMismatch) {
                appendLine("          || { echo \"::error::talaria.school is not serving the talaria site\"; exit 1; }")
            }
            appendLine("      - name: Mark site deployed")
            appendLine("        uses: ./.github/actions/mark-site-deployed")
        }
}
