package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class CiViolation(
    val kind: String,
    val detail: String,
)

public data class CiContractReport(
    val violations: List<CiViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the validate workflow of the site.
 *
 * Pilot decision (2026-12-25): `office` is a private repository with a very low
 * GitHub Actions quota, so validation is **explicit only** (`workflow_dispatch`)
 * and must **never** run automatically after a push or on a pull request.
 *
 * The workflow lives at the office root (`.github/workflows/<validate>`), found by
 * walking up from the site project dir (hermetic Cercle 1). The contract:
 *
 *   - the workflow exists;
 *   - it exposes `workflow_dispatch` (manual launch);
 *   - it has no `push` trigger;
 *   - it has no `pull_request` trigger;
 *   - a job step runs the full suite (`posTest` in bakery, since SS-8c).
 */
public class CiContractGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    public fun verify(projectDir: File): CiContractReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return CiContractReport(
                listOf(CiViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val workflow = workflowFileOf(projectDir)
        if (!workflow.exists() || !workflow.isFile) {
            return CiContractReport(listOf(CiViolation(MISSING_WORKFLOW, spec.workflows.validate)))
        }

        val text = workflow.readText()
        val onBlock = section(text, "on:")
        val jobsBlock = section(text, "jobs:")

        val violations =
            buildList {
                if (!MANUAL_TRIGGER.containsMatchIn(onBlock)) {
                    add(CiViolation(MISSING_MANUAL_TRIGGER, "$spec.workflows.validate → on.workflow_dispatch"))
                }
                if (PUSH_TRIGGER.containsMatchIn(onBlock)) {
                    add(CiViolation(PUSH_TRIGGER_FORBIDDEN, "$spec.workflows.validate → on.push (explicit-only policy)"))
                }
                if (PULL_REQUEST_TRIGGER.containsMatchIn(onBlock)) {
                    add(CiViolation(PULL_REQUEST_TRIGGER_FORBIDDEN, "$spec.workflows.validate → on.pull_request (explicit-only policy)"))
                }
                if (!CHECK_STEP.containsMatchIn(jobsBlock)) {
                    add(CiViolation(MISSING_CHECK_STEP, "$spec.workflows.validate → ./gradlew posTest"))
                }
            }

        return CiContractReport(violations)
    }

    /**
     * Walk up the ancestors from the project dir to the repository root that
     * carries `.github/workflows/<workflow>`. The layout is `office/sites/<site>`
     * locally and on CI, so the root is normally two levels up — but a fixed
     * `parent.parent` assumption is fragile (the S-085 CI run proved it: the unit
     * test worker resolved `"."` to the repository root, not the site dir). Walking
     * up is hermetic and works from any ancestor.
     */
    private fun workflowFileOf(projectDir: File): File =
        generateSequence(projectDir.absoluteFile) { it.parentFile }
            .map { it.resolve(spec.workflows.validate) }
            .firstOrNull { it.isFile }
            ?: projectDir.absoluteFile.resolve(spec.workflows.validate)

    /**
     * The text of a top-level YAML section (`on:` / `jobs:`): the lines after its
     * key, up to the next top-level key (a non-blank line starting at column 0).
     * The guard reasons on the committed shape, not a parsed document, so it needs
     * no YAML dependency (hermetic Cercle 1).
     */
    private fun section(
        yaml: String,
        key: String,
    ): String {
        val lines = yaml.lines()
        val keyLine = lines.indexOfFirst { it == key || it.startsWith("$key ") }
        if (keyLine < 0) return ""
        val body = StringBuilder()
        for (index in keyLine + 1 until lines.size) {
            val line = lines[index]
            val isTopLevel = line.isNotBlank() && !line.startsWith(" ") && !line.startsWith("\t")
            if (isTopLevel) break
            body.appendLine(line)
        }
        return body.toString()
    }

    public companion object {
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_WORKFLOW: String = "missing-validate-workflow"
        public const val MISSING_MANUAL_TRIGGER: String = "missing-manual-trigger"
        public const val PUSH_TRIGGER_FORBIDDEN: String = "push-trigger-forbidden"
        public const val PULL_REQUEST_TRIGGER_FORBIDDEN: String = "pull-request-trigger-forbidden"
        public const val MISSING_CHECK_STEP: String = "missing-check-step"

        /** A `workflow_dispatch:` trigger nested under `on:` (indented one level). */
        private val MANUAL_TRIGGER = Regex("""(?m)^\s{2}workflow_dispatch\s*:""")

        /** A `push:` trigger nested under `on:` (indented one level) — forbidden. */
        private val PUSH_TRIGGER = Regex("""(?m)^\s{2}push\s*:""")

        /** A `pull_request:` trigger nested under `on:` — forbidden. */
        private val PULL_REQUEST_TRIGGER = Regex("""(?m)^\s{2}pull_request\s*:""")

        /**
         * The full verification command the workflow must run. Since the site is
         * data-only (SS-8c), the suite lives in bakery `posTest` (plus the
         * node runtime tests); the historical site `check` is accepted too.
         */
        private val CHECK_STEP = Regex("""gradlew[^\n]*\b(?:check|posTest)\b""")
    }
}
