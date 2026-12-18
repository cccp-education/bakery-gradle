package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.audit.ArtifactIntegrityEntry
import bakery.i18n.audit.ArtifactIntegrityScanner
import bakery.i18n.deploy.DeploymentFinding
import bakery.i18n.deploy.DeploymentPolicy
import bakery.i18n.deploy.VariantDeploymentAudit
import bakery.i18n.variant.VariantLayout
import bakery.site.appearance.ChromeSurfaceAudit
import bakery.site.appearance.ChromeSurfaceSpec

/**
 * SS-7-6 — the **deployed-site audit**: the generic deployment guard (presence,
 * convergence, copy-FR, structure, html lang) plus the artifact-integrity
 * measurement (lost macros/options, refusals, wrong script) filtered by the
 * site-owned baseline.
 *
 * Pure: a [VariantLayout], a [DeploymentPolicy] and a baseline in; findings out.
 * The consumer supplies the data; bakery owns the mechanics and its tests.
 */
object DeployedSiteAudit {

    data class Report(
        val findings: List<DeploymentFinding>,
        val artifacts: List<ArtifactIntegrityEntry>,
        val undocumented: List<ArtifactIntegrityEntry>,
        val chrome: List<ChromeSurfaceAudit.Violation> = emptyList(),
    ) {
        val verdict: Boolean get() = findings.isEmpty() && undocumented.isEmpty() && chrome.isEmpty()
    }

    fun audit(
        layout: VariantLayout,
        policy: DeploymentPolicy,
        baseline: ArtifactIntegrityBaseline = ArtifactIntegrityBaseline(),
        labelsRoot: java.io.File? = null,
        chromeSurfaces: List<ChromeSurfaceSpec> = emptyList(),
    ): Report {
        val findings = VariantDeploymentAudit.verify(layout, policy)
        val artifacts =
            ArtifactIntegrityScanner.scan(
                layout = layout,
                languages = policy.supportedLanguages,
                referenceLanguage = policy.referenceLanguage,
            )
        val undocumented = artifacts.filterNot { baseline.permits(it.language, it.kind, it.path) }
        val chrome =
            if (labelsRoot != null && chromeSurfaces.isNotEmpty()) {
                ChromeSurfaceAudit.audit(
                    layout = layout,
                    languages = policy.supportedLanguages,
                    defaultLanguage = policy.referenceLanguage,
                    reportRoot = layout.bakeRoot,
                    labelsRoot = labelsRoot,
                    surfaces = chromeSurfaces,
                )
            } else {
                emptyList()
            }
        return Report(findings, artifacts, undocumented, chrome)
    }
}
