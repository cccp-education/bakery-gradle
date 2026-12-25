package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the CI guard.
 *
 * Pilot decision (2026-12-25): `office` is a private repository with a very low
 * GitHub Actions quota, so validation is explicit only (`workflow_dispatch`) and
 * must never run automatically after a push or on a pull request. The guard also
 * locks the full suite (`check` / `posTest`) in the validate workflow.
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
    fun `verify reports a workflow without manual dispatch`() {
        val project = officeTree(workflow = workflow(dispatch = false, push = true))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_MANUAL_TRIGGER)
    }

    @Test
    fun `verify reports a forbidden push trigger`() {
        val project = officeTree(workflow = workflow(push = true))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.PUSH_TRIGGER_FORBIDDEN)
    }

    @Test
    fun `verify reports a forbidden pull request trigger`() {
        val project = officeTree(workflow = workflow(pullRequest = true))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.PULL_REQUEST_TRIGGER_FORBIDDEN)
    }

    @Test
    fun `verify reports a workflow that never runs the full check`() {
        val project = officeTree(workflow = workflow(checkStep = false))

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CiContractGuard.MISSING_CHECK_STEP)
    }

    @Test
    fun `verify accepts a compliant manual-only workflow`() {
        val project = officeTree(workflow = workflow())

        val result = CiContractGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("A compliant workflow must pass: ${result.violations}")
            .isTrue
    }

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
        dispatch: Boolean = true,
        push: Boolean = false,
        pullRequest: Boolean = false,
        checkStep: Boolean = true,
    ): String =
        buildString {
            appendLine("name: Valider talaria (dry-run)")
            appendLine()
            appendLine("on:")
            if (dispatch) appendLine("  workflow_dispatch:")
            if (push) appendLine("  push:")
            if (pullRequest) appendLine("  pull_request:")
            appendLine()
            appendLine("jobs:")
            appendLine("  validate:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - uses: actions/checkout@v4")
            if (checkStep) {
                appendLine("      - name: Check talaria build")
                appendLine("        working-directory: sites/talaria.school")
                appendLine("        run: ./gradlew --no-daemon posTest")
            }
        }
}
