package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

data class CiViolation(
    val kind: String,
    val detail: String,
)

data class CiContractReport(
    val violations: List<CiViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the validate workflow of the site against the S-084 failure mode.
 *
 * S-084 (2026-09-30) opened `BrandBookGuardTest` and found it had been failing
 * since S-083: the fixture wrote `BRAND.adoc` *before* creating its parent
 * directory (`File.writeText` does not create parents). The failure had been
 * **invisible for two sessions** because `the validate workflow (site data)` is
 * `workflow_dispatch`-only — the full suite only ran when someone launched it by
 * hand. This is the same class as bakery S-243 ("a CI dead in configuration masks
 * all downstream test debt") and the S-080 discovery.
 *
 * A guard that locks the workflow is the systematic fix: the S-084 lesson can no
 * longer be quietly reverted, and every push re-runs `check` (unit + functional +
 * cucumber + node) so a latent failure is caught at the commit that introduces it.
 *
 * The workflow lives at the office root (`.github/workflows/the validate workflow (site data)`),
 * two levels above the site project dir (`the site project dir`). The
 * contract, on the committed text:
 *
 *   - the workflow exists;
 *   - it triggers on `push` (not only `workflow_dispatch`);
 *   - that `push` is **path-scoped** to the site, so unrelated pushes stay cheap;
 *   - a job step runs the full suite (`posTest` in bakery, since SS-8c).
 */
class CiContractGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    fun verify(projectDir: File): CiContractReport {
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
        val sitePath = Regex(Regex.escape(projectDir.name))

        val violations =
            buildList {
                if (!PUSH_TRIGGER.containsMatchIn(onBlock)) {
                    add(CiViolation(MISSING_PUSH_TRIGGER, "$spec.workflows.validate → on.push"))
                } else if (!PUSH_PATHS.containsMatchIn(onBlock) || !sitePath.containsMatchIn(onBlock)) {
                    add(CiViolation(MISSING_PUSH_PATHS, "$spec.workflows.validate → on.push.paths (scope to the site)"))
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

    companion object {
        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"
        const val MISSING_WORKFLOW = "missing-validate-workflow"
        const val MISSING_PUSH_TRIGGER = "missing-push-trigger"
        const val MISSING_PUSH_PATHS = "missing-push-paths"
        const val MISSING_CHECK_STEP = "missing-check-step"

        /** A `push:` trigger nested under `on:` (indented one level). */
        private val PUSH_TRIGGER = Regex("""(?m)^\s{2}push\s*:""")

        /** A `paths:` key inside the push trigger. */
        private val PUSH_PATHS = Regex("""(?m)^\s{4,}paths\s*:""")

        /**
         * The full verification command the workflow must run. Since the site is
         * data-only (SS-8c), the suite lives in bakery `posTest` (plus the
         * node runtime tests); the historical site `check` is accepted too.
         */
        private val CHECK_STEP = Regex("""gradlew[^\n]*\b(?:check|posTest)\b""")
    }
}
