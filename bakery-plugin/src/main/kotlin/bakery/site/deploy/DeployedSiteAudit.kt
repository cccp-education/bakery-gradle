package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.audit.ArtifactIntegrityEntry
import bakery.i18n.audit.ArtifactIntegrityScanner
import bakery.i18n.deploy.DeploymentFinding
import bakery.i18n.deploy.DeploymentPolicy
import bakery.i18n.deploy.VariantDeploymentAudit
import bakery.i18n.variant.VariantLayout
import bakery.langswitch.LangSwitchReachabilityAudit
import bakery.seo.SeoHeadLocaleAudit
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

    data class SeoHeadViolation(
        val language: String,
        val path: String,
        val defect: SeoHeadLocaleAudit.Defect,
    )

    data class Report(
        val findings: List<DeploymentFinding>,
        val artifacts: List<ArtifactIntegrityEntry>,
        val undocumented: List<ArtifactIntegrityEntry>,
        val chrome: List<ChromeSurfaceAudit.Violation> = emptyList(),
        val seoHead: List<SeoHeadViolation> = emptyList(),
        val langSwitch: List<LangSwitchReachabilityAudit.Violation> = emptyList(),
        val diagrams: List<DiagramIntegrityAudit.Violation> = emptyList(),
    ) {
        val verdict: Boolean
            get() =
                findings.isEmpty() &&
                    undocumented.isEmpty() &&
                    chrome.isEmpty() &&
                    seoHead.isEmpty() &&
                    langSwitch.isEmpty() &&
                    diagrams.isEmpty()
    }

    fun audit(
        layout: VariantLayout,
        policy: DeploymentPolicy,
        baseline: ArtifactIntegrityBaseline = ArtifactIntegrityBaseline(),
        labelsRoot: java.io.File? = null,
        chromeSurfaces: List<ChromeSurfaceSpec> = emptyList(),
        headerTemplate: String = "header.thyme",
        menuTemplate: String = "menu.thyme",
        diagramBaseline: Set<String> = emptySet(),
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
        val seoHead =
            buildList {
                fun inspect(
                    file: java.io.File,
                    language: String,
                ) {
                    if (!file.isFile) return
                    SeoHeadLocaleAudit.audit(file.readText(Charsets.UTF_8), language, policy.referenceLanguage).forEach {
                        add(SeoHeadViolation(language, file.toRelativeString(layout.bakeRoot), it))
                    }
                }
                inspect(layout.referenceTemplates.resolve(headerTemplate), policy.referenceLanguage)
                policy.targetLanguages.forEach { language ->
                    inspect(layout.templates(language).resolve(headerTemplate), language)
                }
            }
        // A site without a menu has no switcher: the audit is a no-op, never a
        // false "missing menu" (the site's own contract owns that diagnostic).
        val langSwitch =
            if (layout.referenceTemplates.resolve(menuTemplate).isFile) {
                LangSwitchReachabilityAudit.audit(
                    layout = layout,
                    supported = policy.supportedLanguages,
                    referenceLanguage = policy.referenceLanguage,
                    menuTemplate = menuTemplate,
                )
            } else {
                emptyList()
            }
        val diagrams =
            DiagramIntegrityAudit.audit(
                layout = layout,
                languages = policy.supportedLanguages,
                referenceLanguage = policy.referenceLanguage,
                baseline = diagramBaseline,
            )
        return Report(findings, artifacts, undocumented, chrome, seoHead, langSwitch, diagrams)
    }
}
