// SPDX-License-Identifier: Apache-2.0
package bakery.smoke

import bakery.verify.LinkIntegrityAudit
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.gradle.testkit.runner.UnexpectedBuildFailure
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * GBL-019 US-6 — deliverable smoke of the baked static site (rollout).
 *
 * The smoke drives the **production** bakery plugin (TestKit, offline, no
 * network, no LLM) on a reduced, versioned JBake fixture and asserts usage
 * properties of the produced site: pages rendered, target article readable,
 * zero dead internal link (production [LinkIntegrityAudit]), OG image present
 * and a real PNG. The fixture carries a **domain defect**: a draft page under
 * `content/draft/` with an `[ILLISIBLE]` marker and a dangling cross-reference.
 * The `.jbakeignore` production exclusion must keep it out of the published
 * tree, so a site that leaks a draft (or its dead link) fails here.
 *
 * The verdict is recorded as TSV in the `smoke.checksFile` system property file;
 * `writeSmokeReport` derives the verdict and writes `build/smoke/report.json`.
 */
@Tag("smoke")
class BakerySmokeTest {
    @field:TempDir
    lateinit var workDir: File

    @Test
    fun `dirty fixture bakes into a usable static site`() {
        val started = System.currentTimeMillis()
        val checks = mutableListOf<Check>()
        var failure: Throwable? = null
        try {
            bakeAndCheck(checks)
        } catch (e: Throwable) {
            // The checks file must exist even when the harness breaks: a report is
            // the whole point of the convention (GBL-019 D7).
            checks += Check(id = "smoke-harness", passed = false, detail = oneLine("${e.javaClass.simpleName}: ${e.message}"))
            failure = e
        } finally {
            writeChecks(checks, System.currentTimeMillis() - started)
        }
        failure?.let { throw it }

        // Usage property — the reader can browse the site: every check passed.
        assertEquals(emptyList(), checks.filterNot { it.passed }, "every smoke check must pass")
    }

    private fun bakeAndCheck(checks: MutableList<Check>) {
        val fixtureRoot = fixture("smoke/fixture")
        val fixtureSite = fixtureRoot.resolve("site")
        val dirtyDraft = fixtureSite.resolve("content/draft/0000_dirty_draft.adoc")
        val dirtySource = dirtyDraft.readText()
        val defectCarried =
            dirtySource.contains("[ILLISIBLE]") &&
                dirtySource.contains("missing-target.adoc") &&
                dirtySource.contains(":jbake-status: draft")
        checks +=
            Check(
                id = "fixture-carries-defect",
                passed = defectCarried,
                detail = "draft carries [ILLISIBLE], a dangling xref and :jbake-status: draft",
            )

        val projectDir = workDir.resolve("consumer").apply { mkdirs() }
        fixtureSite.copyRecursively(projectDir.resolve("site"), overwrite = true)
        projectDir.resolve("site.yml").writeText(fixtureRoot.resolve("bakery.yml").readText())
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement { repositories { mavenLocal(); gradlePluginPortal() } }
            rootProject.name = "bakery-smoke-consumer"
            """.trimIndent() + "\n",
        )
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("education.cccp.bakery") }
            bakery { configPath.set(file("site.yml").absolutePath) }
            """.trimIndent() + "\n",
        )

        val result =
            try {
                GradleRunner
                    .create()
                    .withProjectDir(projectDir)
                    .withPluginClasspath()
                    .withArguments("bake", "--offline", "--console=plain")
                    .build()
            } catch (e: UnexpectedBuildFailure) {
                checks += Check(id = "bake-succeeded", passed = false, detail = oneLine(outputTail(e.buildResult.output)))
                return
            }
        val bakeOutcome = result.task(":bake")?.outcome
        checks +=
            Check(
                id = "bake-succeeded",
                passed = bakeOutcome == TaskOutcome.SUCCESS && result.output.contains("BUILD SUCCESSFUL"),
                detail = "bake outcome=$bakeOutcome",
            )

        val outputDir = projectDir.resolve("build/bake")
        val pages =
            outputDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "html" }
                .map { it.relativeTo(outputDir).invariantSeparatorsPath }
                .sorted()
                .toList()
        val expectedPages =
            setOf(
                "index.html",
                "about.html",
                "blog/2025/0000_smoke_post.html",
            )
        checks +=
            Check(
                id = "pages-rendered",
                passed = pages.size >= expectedPages.size && pages.containsAll(expectedPages),
                detail = "pages=${pages.size} expected=$expectedPages actual=$pages",
            )

        val postFile = outputDir.resolve("blog/2025/0000_smoke_post.html")
        val postHtml = if (postFile.isFile) postFile.readText() else ""
        val articleOk =
            postHtml.contains("Smoke Target Article") &&
                postHtml.contains("Deliverable smoke target article body")
        checks +=
            Check(
                id = "target-article-present",
                passed = articleOk,
                detail = "target article rendered with its title and body",
            )

        val deadLinks = LinkIntegrityAudit.audit(outputDir, pages)
        checks +=
            Check(
                id = "links-integrity",
                passed = deadLinks.isEmpty(),
                detail = "deadLinks=${deadLinks.size} ${deadLinks.take(5)}",
            )

        val bakedHtml = pages.map { outputDir.resolve(it).readText() }
        val draftLeaked =
            pages.any { it.contains("draft/0000_dirty_draft") } ||
                bakedHtml.any { it.contains("[ILLISIBLE]") || it.contains("missing-target.html") }
        checks +=
            Check(
                id = "draft-defect-excluded",
                passed = !draftLeaked,
                detail = "draft page and its dead link excluded from the baked tree (jbakeignore)",
            )

        val ogImage = outputDir.resolve("assets/og-images/fr/blog/2025/0000_smoke_post.png")
        val ogImageReadable =
            ogImage.isFile &&
                runCatching { ImageIO.read(ogImage) }.getOrNull()?.let { image ->
                    image.width > 0 && image.height > 0
                } == true
        val ogReferenced =
            postHtml.contains("og:image") &&
                postHtml.contains("/assets/og-images/fr/blog/2025/0000_smoke_post.png")
        checks +=
            Check(
                id = "og-image-present",
                passed = ogImageReadable && ogReferenced,
                detail = "pngPresent=${ogImage.isFile} readable=$ogImageReadable referenced=$ogReferenced",
            )

        val totalBytes = pages.sumOf { outputDir.resolve(it).length() }
        checks +=
            Check(
                id = "site-not-blank",
                passed = totalBytes > MIN_SITE_BYTES,
                detail = "htmlBytes=$totalBytes expected>$MIN_SITE_BYTES",
            )
    }

    private fun fixture(path: String): File {
        val resource = javaClass.classLoader.getResource(path) ?: fail("fixture not found on the classpath: $path")
        return File(resource.toURI())
    }

    private fun outputTail(output: String): String {
        val lines = output.lineSequence().filter { it.isNotBlank() }.toList()
        return lines.takeLast(3).joinToString(" | ")
    }

    private fun oneLine(value: String): String = value.replace(Regex("\\s+"), " ").replace("\t", " ").trim()

    private fun writeChecks(
        checks: List<Check>,
        durationMs: Long,
    ) {
        val target = System.getProperty("smoke.checksFile") ?: return
        val file = File(target)
        file.parentFile?.mkdirs()
        file.writeText(
            buildString {
                appendLine("artifact=site")
                appendLine("durationMs=$durationMs")
                checks.forEach { check ->
                    appendLine("${if (check.passed) "PASS" else "FAIL"}\t${check.id}\t${oneLine(check.detail)}")
                }
            },
        )
    }

    private data class Check(
        val id: String,
        val passed: Boolean,
        val detail: String,
    )

    private companion object {
        const val MIN_SITE_BYTES = 500L
    }
}
