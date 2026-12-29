package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class SmokeViolation(
    val kind: String,
    val detail: String,
)

public data class PostDeploySmokeReport(
    val violations: List<SmokeViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the post-deploy smoke step of the talaria deploy workflow
 * (EPIC T-DEPLOY-404, US-3).
 *
 * On 2026-10-01 a concurrent producer (`cheroliv/training-catalogue`) force-pushed
 * the **shared** Pages repository `pages-content/trainings` and dropped the
 * `CNAME`, detaching `talaria.school` (GitHub Pages "Site not found" 404). The
 * regression was only discovered **two days later**: the deploy workflow was green
 * because it never verified what the live domain actually served. The 404 root
 * cause was already framed in S-061 (C-1→C-5) and its recurrence is exactly what
 * that cadrage predicted.
 *
 * This guard locks a smoke step inside the deploy workflow so the class is closed
 * where the debt stays invisible (same family as `CiContractGuard`, S-085, and
 * bakery S-243): any future clobber fails the workflow **at the commit that causes
 * it** — `curl` the canonical host, assert the served content is the talaria site,
 * and fail the run on any mismatch.
 *
 * The workflow lives at the office root (`.github/workflows/deploy-talaria.yml`),
 * two levels above the site project dir. The contract, on the committed text:
 *
 *   - the deploy workflow exists;
 *   - it carries a step that `curl`s the **canonical host** (the committed
 *     `site.yml.example → bake.cname`, never the live secret) — a smoke that hits
 *     any other host would not detect the domain detach;
 *   - that step asserts the **served content** (greps a non-empty marker), so a
 *     foreign bake served at the domain fails the run;
 *   - a mismatch **fails the workflow** (`exit 1`), never warns silently.
 */
public class PostDeploySmokeGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    public fun verify(projectDir: File): PostDeploySmokeReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return PostDeploySmokeReport(
                listOf(SmokeViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val workflow = workflowFileOf(projectDir)
        if (!workflow.exists() || !workflow.isFile) {
            return PostDeploySmokeReport(listOf(SmokeViolation(MISSING_WORKFLOW, spec.workflows.deploy)))
        }

        val example = projectDir.resolve(EXAMPLE_FILE)
        val canonicalHost =
            example
                .takeIf { it.isFile }
                ?.readText()
                ?.let(::cnameOf)
                .orEmpty()

        val steps = stepBlocks(withoutComments(workflow.readText()))
        val curlSteps = steps.filter { CURL_INVOCATION.containsMatchIn(it) }

        val violations =
            buildList {
                if (canonicalHost.isBlank()) {
                    add(SmokeViolation(MISSING_CNAME, "$EXAMPLE_FILE → bake.cname"))
                }
                when {
                    curlSteps.isEmpty() ->
                        add(SmokeViolation(MISSING_SMOKE_STEP, "$spec.workflows.deploy → a post-deploy `curl` smoke step"))
                    canonicalHost.isNotBlank() -> {
                        // The *curl invocation* must reach the canonical host — not the
                        // step's error-message text (which legitimately names the site).
                        val smoke = curlSteps.filter { step -> step.lines().any { CURL_LINE.containsMatchIn(it) && it.contains(canonicalHost) } }
                        if (smoke.isEmpty()) {
                            add(SmokeViolation(WRONG_SMOKE_HOST, "$spec.workflows.deploy → smoke must reach $canonicalHost"))
                        } else {
                            val step = smoke.first()
                            if (!MARKER_ASSERTION.containsMatchIn(step)) {
                                add(SmokeViolation(MISSING_SMOKE_MARKER, "$spec.workflows.deploy → smoke asserts the served content"))
                            }
                            if (!FAILURE_ASSERTION.containsMatchIn(step)) {
                                add(SmokeViolation(MISSING_SMOKE_FAILURE, "$spec.workflows.deploy → smoke fails the run on mismatch"))
                            }
                        }
                    }
                }
            }

        return PostDeploySmokeReport(violations)
    }

    /**
     * Walk up the ancestors from the project dir to the repository root that
     * carries `.github/workflows/<workflow>` (the S-085 lesson: `"."` resolves to
     * the repository root in the CI test worker, so a fixed `parent.parent` is
     * fragile).
     */
    private fun workflowFileOf(projectDir: File): File =
        generateSequence(projectDir.absoluteFile) { it.parentFile }
            .map { it.resolve(spec.workflows.deploy) }
            .firstOrNull { it.isFile }
            ?: projectDir.absoluteFile.resolve(spec.workflows.deploy)

    /**
     * Strip YAML comments (a `#` opening a line or preceded by whitespace). A rule
     * cited in a comment is documentation, not a live step — the S-084 lesson
     * (`ResponsiveGuard.withoutComments`): without this, the guard matched its own
     * KDoc mentioning `curl` and selected the wrong step.
     */
    private fun withoutComments(yaml: String): String =
        yaml.lines().joinToString("\n") { line ->
            val hash = line.indexOf('#')
            if (hash < 0 || (hash > 0 && !line[hash - 1].isWhitespace())) line else line.substring(0, hash)
        }

    /**
     * Split a workflow document into its step blocks. A step begins at any
     * indented list item (`- …`) and runs until the next one; grouping is
     * indentation-agnostic and needs no YAML dependency (hermetic Cercle 1).
     */
    private fun stepBlocks(yaml: String): List<String> {
        val blocks = mutableListOf<StringBuilder>()
        yaml.lines().forEach { line ->
            if (STEP_START.containsMatchIn(line)) {
                blocks.add(StringBuilder(line))
            } else if (blocks.isNotEmpty()) {
                blocks.last().append('\n').append(line)
            }
        }
        return blocks.map { it.toString() }
    }

    public companion object {
        public const val EXAMPLE_FILE: String = "site.yml.example"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_WORKFLOW: String = "missing-deploy-workflow"
        public const val MISSING_CNAME: String = "missing-cname"
        public const val MISSING_SMOKE_STEP: String = "missing-smoke-step"
        public const val WRONG_SMOKE_HOST: String = "wrong-smoke-host"
        public const val MISSING_SMOKE_MARKER: String = "missing-smoke-marker"
        public const val MISSING_SMOKE_FAILURE: String = "missing-smoke-failure"

        private val STEP_START = Regex("""^\s*-\s""")

        /** A live `curl` invocation (not a `curl` word in a comment — comments are stripped first). */
        private val CURL_INVOCATION = Regex("""\bcurl\b""")

        /** The line actually invoking `curl`; the canonical host must appear on it. */
        private val CURL_LINE = Regex("""\bcurl\b[^\n]*""")

        /**
         * The smoke must assert the served content with a text search. We detect
         * the *presence* of `grep`/`rg` in the step rather than its exact pattern:
         * the marker legitimately contains quotes (e.g. `'id="site-header"'`), so
         * any "quoted token" regex would be brittle. The literal expected content
         * is additionally pinned by the functional test (`id="site-header"`).
         */
        private val MARKER_ASSERTION = Regex("""\b(?:grep|rg)\b""")
        private val FAILURE_ASSERTION = Regex("""\bexit\s+1\b""")
        private val CNAME_LINE = Regex("""^\s*cname\s*:\s*["']?([^"'\s#]+)""", RegexOption.MULTILINE)

        /** The declared canonical domain (`bake.cname`), or blank. */
        public fun cnameOf(exampleText: String): String =
            CNAME_LINE
                .find(exampleText)
                ?.groupValues
                ?.get(1)
                .orEmpty()
    }
}
