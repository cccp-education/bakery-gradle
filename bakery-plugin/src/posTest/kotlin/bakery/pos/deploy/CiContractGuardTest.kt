package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the CI guard (EPIC T-CI-TRIGGER, S-085).
 *
 * S-084 surfaced a latent test failure (`BrandBookGuardTest` wrote `BRAND.adoc`
 * before `mkdirs()`) that had been dead for two sessions because
 * `validate-talaria.yml` was `workflow_dispatch`-only: the suite never ran unless
 * someone launched it by hand. The lesson (family S-080/S-269) is that a CI that
 * does not run on push **masks the whole downstream test debt**.
 *
 * This guard locks the validate workflow as a push-triggered, path-scoped job
 * that runs the full `check` (unit + functional + cucumber + node). It is the
 * systematic closure of the S-084 class: no future session can quietly revert
 * the workflow to manual-only and hide a failing test again.
 */
class CiContractGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria validate workflow`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = CiContractGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Validate-workflow violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-ci-${System.nanoTime()}")

        val result = CiContractGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `verify reports a missing validate workflow`() {
        val project = officeTree(workflow = null)

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_WORKFLOW)
    }

    @Test
    fun `verify reports a workflow that only runs on dispatch`() {
        val project = officeTree(workflow = workflow(push = null))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_PUSH_TRIGGER)
    }

    @Test
    fun `verify reports a push trigger without a site path filter`() {
        val project = officeTree(workflow = workflow(push = pushBlock(paths = listOf("'engine/**'"))))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_PUSH_PATHS)
    }

    @Test
    fun `verify reports a workflow that never runs the full check`() {
        val project = officeTree(workflow = workflow(push = pushBlock(), checkStep = false))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_CHECK_STEP)
    }

    @Test
    fun `verify accepts a compliant push-triggered workflow`() {
        val project = officeTree(workflow = workflow(push = pushBlock()))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("A compliant workflow must pass: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    /**
     * A minimal office tree: `<root>/sites/talaria.school` is the project dir the
     * guard is given, and `<root>/.github/workflows/validate-talaria.yml` is the
     * workflow it audits.
     */
    private fun officeTree(workflow: String?): File {
        val root = File(System.getProperty("java.io.tmpdir"), "talaria-ci-test-${System.nanoTime()}")
        val project = File(root, "sites/talaria.school")
        project.mkdirs()
        if (workflow != null) {
            val file = File(root, PosSiteData.posSpec().workflows.validate)
            file.parentFile.mkdirs()
            file.writeText(workflow)
        }
        return project
    }

    private fun workflow(
        push: String?,
        checkStep: Boolean = true,
    ): String =
        buildString {
            appendLine("name: Valider talaria (dry-run)")
            appendLine()
            appendLine("on:")
            if (push != null) {
                appendLine(push)
            }
            appendLine("  workflow_dispatch:")
            appendLine()
            appendLine("jobs:")
            appendLine("  validate:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - uses: actions/checkout@v4")
            if (checkStep) {
                appendLine("      - name: Check talaria build")
                appendLine("        working-directory: sites/talaria.school")
                appendLine("        run: ./gradlew --no-daemon check")
            }
        }

    private fun pushBlock(paths: List<String> = listOf("'sites/talaria.school/**'")): String =
        buildString {
            appendLine("  push:")
            appendLine("    branches: [main]")
            appendLine("    paths:")
            paths.forEach { appendLine("      - $it") }
        }.trimEnd()
}
