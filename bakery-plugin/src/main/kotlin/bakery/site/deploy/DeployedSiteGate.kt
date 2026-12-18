package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.audit.LanguageCoverageBaseline
import bakery.i18n.deploy.DeploymentPolicy
import bakery.i18n.variant.VariantLayout
import bakery.site.structure.DeploymentSpec
import bakery.site.structure.SiteStructureModel
import java.io.File

/**
 * SS-7-7 — the single mapping from a site's data (`site.model.yml` + tree) to the
 * deployed-site audit. Both the blocking gate (`verifyDeployedSite`) and the
 * report (`reportDeployedSite`) consume it, so their measurement can never drift.
 *
 * A model without a `deployment` section is a strict no-op: [audit] returns
 * `null` and the caller decides how to report it.
 */
internal object DeployedSiteGate {
    data class Result(
        val model: SiteStructureModel,
        val layout: VariantLayout,
        val spec: DeploymentSpec,
        val policy: DeploymentPolicy,
        val report: DeployedSiteAudit.Report,
    )

    fun audit(
        site: File,
        model: SiteStructureModel,
    ): Result? {
        val spec = model.deployment ?: return null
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
                    error("Artifact baseline not found: ${baselineFile.path} (declared by deployment.artifactBaseline)")
                }
                ArtifactIntegrityBaseline.parse(baselineFile.readText())
            }

        val coverageBaseline =
            if (spec.languageCoverageBaseline.isBlank()) {
                LanguageCoverageBaseline()
            } else {
                LanguageCoverageBaseline.read(site.resolve(spec.languageCoverageBaseline))
            }

        val appearance = model.appearance
        val guards = model.guards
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
                auditCoverage = guards.languageCoverage,
                coverageBaseline = coverageBaseline,
                auditDraftExclusion = guards.draftExclusion,
                legacyTrees = spec.legacyTrees.map { site.resolve(it) }.filter { it.exists() },
                referenceLabelResidue = if (guards.referenceLanguage) spec.referenceLabelResidue else emptySet(),
            )
        return Result(model, layout, spec, policy, report)
    }
}
