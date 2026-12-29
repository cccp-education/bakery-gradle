package bakery.site.deploy

import bakery.BakeryConstants
import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.site.structure.SiteStructureYaml
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * SS-7-7 — `reportDeployedSite`: the operator's read-only measurement of a site,
 * data-driven by `site.model.yml`.
 *
 * It writes deterministic AsciiDoc reports — the artifact-integrity dashboard and
 * the unified translation tree — and, opt-in, the exact baseline text to review
 * and commit. It never fails on a finding: the blocking decision belongs to
 * [VerifyDeployedSiteTask]; this task is the instrument a reprise reads.
 */
@DisableCachingByDefault(because = "Reports over an external site tree")
public abstract class ReportDeployedSiteTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val siteRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val modelFile: RegularFileProperty

    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    @get:Input
    public abstract val writeBaseline: Property<Boolean>

    init {
        group = BakeryConstants.VALIDATE_GROUP
        description = "Writes the deployed-site artifact-integrity and translation-tree reports."
    }

    @TaskAction
    public fun report() {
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
            logger.lifecycle("[reportDeployedSite] no 'deployment' section in $modelPath — no-op")
            return
        }

        val output = outputDir.get().asFile
        output.mkdirs()
        val siteName = site.name

        val artifactReport = output.resolve("artifact-integrity.adoc")
        artifactReport.writeText(ArtifactIntegrityReport.render(result.report.artifacts, siteName))

        val diagramViolations =
            DiagramTranslationAudit.violations(
                layout = result.layout,
                languages = result.policy.supportedLanguages,
                referenceLanguage = result.policy.referenceLanguage,
            )
        val tree = TranslationTreeAudit.of(result.report.violations() + diagramViolations)
        val treeReport = output.resolve("translation-tree.adoc")
        treeReport.writeText(TranslationTreeReport.render(tree, siteName))

        val byKind =
            result.report.artifacts
                .groupingBy { it.kind }
                .eachCount()
                .toSortedMap()
        logger.lifecycle("[reportDeployedSite] artifacts: ${result.report.artifacts.size}")
        byKind.forEach { (kind, count) -> logger.lifecycle("[reportDeployedSite]   $kind: $count") }
        logger.lifecycle(
            "[reportDeployedSite] tree: ${tree.nodes.size} node(s), ${tree.unconverged.size} unconverged",
        )
        tree.unconverged.forEach { node ->
            logger.lifecycle(
                "[reportDeployedSite]   ${node.branch.name.lowercase()} (${node.owner.name.lowercase()}) " +
                    "→ ${node.status.name}: ${node.violations.size}",
            )
        }
        logger.lifecycle("[reportDeployedSite] artifact report: ${artifactReport.absolutePath}")
        logger.lifecycle("[reportDeployedSite] translation tree: ${treeReport.absolutePath}")

        if (writeBaseline.get()) {
            val baseline = output.resolve("artifact-integrity-baseline.txt")
            baseline.writeText(ArtifactIntegrityBaseline.render(result.report.artifacts))
            logger.lifecycle("[reportDeployedSite] baseline: ${baseline.absolutePath}")
        }
    }
}
