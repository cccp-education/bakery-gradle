package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.audit.ArtifactIntegrityEntry
import bakery.i18n.audit.ArtifactIntegrityScanner
import bakery.i18n.audit.AuditViolation
import bakery.i18n.audit.DraftExclusionAudit
import bakery.i18n.audit.LanguageCoverage
import bakery.i18n.audit.LanguageCoverageAuditor
import bakery.i18n.audit.LanguageCoverageBaseline
import bakery.i18n.audit.ReferenceLanguageAudit
import bakery.i18n.deploy.DeploymentDefect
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
public object DeployedSiteAudit {
    public data class SeoHeadViolation(
        val language: String,
        val path: String,
        val defect: SeoHeadLocaleAudit.Defect,
    )

    public data class Report(
        val findings: List<DeploymentFinding>,
        val artifacts: List<ArtifactIntegrityEntry>,
        val undocumented: List<ArtifactIntegrityEntry>,
        val chrome: List<ChromeSurfaceAudit.Violation> = emptyList(),
        val seoHead: List<SeoHeadViolation> = emptyList(),
        val langSwitch: List<LangSwitchReachabilityAudit.Violation> = emptyList(),
        val diagrams: List<DiagramIntegrityAudit.Violation> = emptyList(),
        val coverage: List<LanguageCoverage> = emptyList(),
        val coverageGaps: List<LanguageCoverage> = emptyList(),
        val drafts: List<AuditViolation> = emptyList(),
        val reference: List<AuditViolation> = emptyList(),
    ) {
        /**
         * SS-7-7 — every finding of the gate as a stable `(kind, detail)` pair, so
         * the translation tree and the artifact report share one vocabulary
         * without re-deriving it from the typed sub-reports.
         */
        public fun violations(): List<SiteViolation> =
            buildList {
                findings.forEach { add(SiteViolation(it.defect.kind, it.detail)) }
                undocumented.forEach { add(SiteViolation(it.kind, "${it.language}/${it.path}")) }
                chrome.forEach { add(SiteViolation("untranslated-chrome", "${it.language}/${it.path} → ${it.slot}")) }
                seoHead.forEach { add(SiteViolation(it.defect.kind, "${it.language}/${it.path}")) }
                langSwitch.forEach { add(SiteViolation(it.defect.kind, it.detail)) }
                diagrams.forEach { add(SiteViolation("broken-diagram", it.path)) }
                coverageGaps.forEach { entry ->
                    entry.missing.forEach { add(SiteViolation(DeploymentDefect.MISSING_ARTICLE.kind, "${entry.language}/$it")) }
                }
                drafts.forEach { add(SiteViolation(it.kind, it.detail)) }
                reference.forEach { add(SiteViolation(it.kind, it.detail)) }
            }

        val verdict: Boolean
            get() =
                findings.isEmpty() &&
                    undocumented.isEmpty() &&
                    chrome.isEmpty() &&
                    seoHead.isEmpty() &&
                    langSwitch.isEmpty() &&
                    diagrams.isEmpty() &&
                    coverageGaps.isEmpty() &&
                    drafts.isEmpty() &&
                    reference.isEmpty()
    }

    public fun audit(
        layout: VariantLayout,
        policy: DeploymentPolicy,
        baseline: ArtifactIntegrityBaseline = ArtifactIntegrityBaseline(),
        labelsRoot: java.io.File? = null,
        chromeSurfaces: List<ChromeSurfaceSpec> = emptyList(),
        headerTemplate: String = "header.thyme",
        menuTemplate: String = "menu.thyme",
        diagramBaseline: Set<String> = emptySet(),
        auditCoverage: Boolean = false,
        coverageBaseline: LanguageCoverageBaseline = LanguageCoverageBaseline(),
        auditDraftExclusion: Boolean = false,
        legacyTrees: List<java.io.File> = emptyList(),
        referenceLabelResidue: Set<String> = emptySet(),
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
        val coverage =
            if (auditCoverage) {
                LanguageCoverageAuditor.audit(
                    layout = layout,
                    supportedLanguages = policy.supportedLanguages,
                    referenceLanguage = policy.referenceLanguage,
                )
            } else {
                emptyList()
            }
        val coverageGaps =
            coverage
                .mapNotNull { entry ->
                    val known = coverageBaseline.knownMissing(entry.language)
                    val gaps = entry.missing.filterNot { it in known }
                    if (gaps.isEmpty()) null else entry.copy(missing = gaps)
                }
        val drafts =
            if (auditDraftExclusion) {
                DraftExclusionAudit.audit(
                    layout = layout,
                    languages = policy.supportedLanguages,
                    referenceLanguage = policy.referenceLanguage,
                    legacyTrees = legacyTrees,
                )
            } else {
                emptyList()
            }
        val reference =
            if (referenceLabelResidue.isEmpty()) {
                emptyList()
            } else {
                ReferenceLanguageAudit.audit(layout, referenceLabelResidue)
            }
        return Report(
            findings,
            artifacts,
            undocumented,
            chrome,
            seoHead,
            langSwitch,
            diagrams,
            coverage,
            coverageGaps,
            drafts,
            reference,
        )
    }
}

/** SS-7-7 — one stable deployment violation (kind + reviewable detail). */
public data class SiteViolation(
    val kind: String,
    val detail: String,
)
