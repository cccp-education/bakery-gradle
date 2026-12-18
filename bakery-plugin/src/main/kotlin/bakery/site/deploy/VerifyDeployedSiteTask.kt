package bakery.site.deploy

import bakery.BakeryConstants
import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.variant.VariantLayout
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
 * monotonic.
 */
@DisableCachingByDefault(because = "Verification gate over an external site tree")
abstract class VerifyDeployedSiteTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val siteRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val modelFile: RegularFileProperty

    init {
        group = BakeryConstants.VALIDATE_GROUP
        description = "Verifies a deployed site against its deployment policy and artifact baseline."
    }

    @TaskAction
    fun verify() {
        val modelPath = modelFile.get().asFile
        if (!modelPath.isFile) throw GradleException("Site model not found: ${modelPath.path}")
        val model =
            try {
                SiteStructureYaml.parse(modelPath.readText())
            } catch (e: Exception) {
                throw GradleException("Invalid site model '${modelPath.path}': ${e.message}", e)
            }
        val spec =
            model.deployment ?: run {
                logger.lifecycle("[verifyDeployedSite] no 'deployment' section in $modelPath — no-op")
                return
            }

        val site = siteRoot.get().asFile
        val layout = VariantLayout(site.resolve(model.structure.bakeRoot))
        val referenceLanguage = model.i18n.source
        val languages =
            model.i18n.languages
                .ifEmpty { listOf(referenceLanguage) + layout.discoverLanguages(referenceLanguage) }
                .distinct()
        val policy = spec.toPolicy(languages, referenceLanguage)

        val baseline =
            if (spec.artifactBaseline.isBlank()) {
                ArtifactIntegrityBaseline()
            } else {
                val baselineFile = site.resolve(spec.artifactBaseline)
                if (!baselineFile.isFile) {
                    throw GradleException(
                        "Artifact baseline not found: ${baselineFile.path} (declared by deployment.artifactBaseline)",
                    )
                }
                ArtifactIntegrityBaseline.parse(baselineFile.readText())
            }

        val appearance = model.appearance
        val report =
            DeployedSiteAudit.audit(
                layout = layout,
                policy = policy,
                baseline = baseline,
                labelsRoot = appearance?.let { site.resolve(it.labelsRoot) },
                chromeSurfaces = appearance?.chromeSurfaces.orEmpty(),
                headerTemplate = spec.headerTemplate,
                menuTemplate = spec.menuTemplate,
                diagramBaseline = DiagramIntegrityAudit.baselineFile(site, spec.diagramBaseline),
            )
        if (report.verdict) {
            logger.lifecycle(
                "[verifyDeployedSite] OK — 0 deployment finding(s), " +
                    "${report.artifacts.size} artifact defect(s), 0 undocumented, " +
                    "0 chrome slot(s) pending, 0 SEO-head defect(s), 0 langswitch violation(s), " +
                    "0 blank diagram(s)",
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
        throw GradleException(
            "[verifyDeployedSite] ${report.findings.size} deployment finding(s), " +
                "${report.undocumented.size} undocumented artifact defect(s), " +
                "${report.chrome.size} pending chrome slot(s), " +
                "${report.seoHead.size} SEO-head defect(s), " +
                "${report.langSwitch.size} langswitch violation(s), " +
                "${report.diagrams.size} blank diagram(s)",
        )
    }
}
