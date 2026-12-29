package bakery.site.deploy

import bakery.BakeryConstants
import bakery.site.structure.SiteStructureYaml
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * SS-7-6 — `verifyDeployedSite`: the deployable site gate, data-driven by
 * `site.model.yml` (`deployment:` section) and the site-owned artifact baseline.
 *
 * No `deployment` section is a strict no-op (existing models are unchanged).
 * The task fails on any generic deployment finding or any **undocumented**
 * artifact defect; the baseline keeps the known debt visible and progress-
 * monotonic. The `guards:` flags (SS-7-7) extend the same verdict to the
 * language-coverage, draft/legacy-tree and reference-language constraints, each
 * driven by site data (`deployment.languageCoverageBaseline`, `legacyTrees`,
 * `referenceLabelResidue`), so a data-only consumer keeps its full acceptance
 * without owning the mechanics.
 */
@DisableCachingByDefault(because = "Verification gate over an external site tree")
public abstract class VerifyDeployedSiteTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val siteRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val modelFile: RegularFileProperty

    init {
        group = BakeryConstants.VALIDATE_GROUP
        description = "Verifies a deployed site against its deployment policy and artifact baseline."
    }

    @TaskAction
    public fun verify() {
        val modelPath = modelFile.get().asFile
        if (!modelPath.isFile) throw GradleException("Site model not found: ${modelPath.path}")
        val model =
            try {
                SiteStructureYaml.parse(modelPath.readText())
            } catch (e: Exception) {
                throw GradleException("Invalid site model '${modelPath.path}': ${e.message}", e)
            }
        val site = siteRoot.get().asFile
        val result =
            try {
                DeployedSiteGate.audit(site, model)
            } catch (e: IllegalStateException) {
                throw GradleException(e.message ?: "Invalid deployment data", e)
            }
        if (result == null) {
            logger.lifecycle("[verifyDeployedSite] no 'deployment' section in $modelPath — no-op")
            return
        }
        val report = result.report
        if (report.verdict) {
            logger.lifecycle(
                "[verifyDeployedSite] OK — 0 deployment finding(s), " +
                    "${report.artifacts.size} artifact defect(s), 0 undocumented, " +
                    "0 chrome slot(s) pending, 0 SEO-head defect(s), 0 langswitch violation(s), " +
                    "0 blank diagram(s), ${report.coverage.size} coverage row(s) with 0 new gap, " +
                    "0 draft/legacy-tree violation(s), 0 reference-language residue",
            )
            return
        }

        report.findings.forEach { logger.error("[verifyDeployedSite] FINDING {} {}", it.defect, it.detail) }
        report.undocumented.forEach {
            logger.error("[verifyDeployedSite] UNDOCUMENTED {} {}/{}", it.kind, it.language, it.path)
        }
        report.chrome.forEach {
            logger.error("[verifyDeployedSite] CHROME {} {} → {}", it.language, it.path, it.slot)
        }
        report.seoHead.forEach {
            logger.error("[verifyDeployedSite] SEO {} {} → {}", it.language, it.path, it.defect.kind)
        }
        report.langSwitch.forEach {
            logger.error("[verifyDeployedSite] LANGSWITCH {} {}", it.defect.kind, it.detail)
        }
        report.diagrams.forEach {
            logger.error("[verifyDeployedSite] BLANK-DIAGRAM {}", it.path)
        }
        report.coverageGaps.forEach { entry ->
            entry.missing.forEach {
                logger.error("[verifyDeployedSite] COVERAGE {} missing {}", entry.language, it)
            }
        }
        report.drafts.forEach {
            logger.error("[verifyDeployedSite] DRAFT {} {}", it.kind, it.detail)
        }
        report.reference.forEach {
            logger.error("[verifyDeployedSite] REFERENCE {} {}", it.kind, it.detail)
        }
        throw GradleException(
            "[verifyDeployedSite] ${report.findings.size} deployment finding(s), " +
                "${report.undocumented.size} undocumented artifact defect(s), " +
                "${report.chrome.size} pending chrome slot(s), " +
                "${report.seoHead.size} SEO-head defect(s), " +
                "${report.langSwitch.size} langswitch violation(s), " +
                "${report.diagrams.size} blank diagram(s), " +
                "${report.coverageGaps.sumOf { it.missing.size }} new coverage gap(s), " +
                "${report.drafts.size} draft/legacy-tree violation(s), " +
                "${report.reference.size} reference-language residue(s)",
        )
    }
}
