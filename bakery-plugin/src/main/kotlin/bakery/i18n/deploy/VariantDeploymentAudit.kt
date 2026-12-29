package bakery.i18n.deploy

import bakery.i18n.variant.VariantLayout

/**
 * CHE-DEPLOY-MINCE (US-1) — the orchestrator of the generic deployment guard: it
 * walks the reference tree and every variant, delegating each guard to a pure
 * sub-audit and preserving the historic violation order (so the consumer's report
 * and translation tree are byte-identical to the pre-extraction contract).
 *
 * The consumer maps each [DeploymentDefect] to its own stable kind and adds its
 * surface contracts (chrome, SEO, diagrams, artifact). Ported verbatim from the
 * cheroliv.com deployment contract (S-123).
 */
public object VariantDeploymentAudit {
    public fun verify(
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val findings = mutableListOf<DeploymentFinding>()

        if (!layout.bakeRoot.exists()) {
            return listOf(DeploymentFinding(DeploymentDefect.MISSING_DIRECTORY, layout.bakeRoot.name))
        }

        policy.targetLanguages.forEach { language ->
            if (!layout.variant(language).exists()) {
                findings += DeploymentFinding(DeploymentDefect.MISSING_VARIANT, language)
                return@forEach
            }
            findings += TemplatePresenceAudit.structural(language, layout, policy)
            findings += PageStructureAudit.page(language, layout, policy)
            findings += TemplateCopyAudit.byteIdentical(language, layout, policy)
            findings += TemplateCopyAudit.attributes(language, layout, policy)
            findings += TemplateCopyAudit.visibleText(language, layout, policy)
            findings += ArticleCopyAudit.missing(language, layout, policy)
            findings += ArticleCopyAudit.text(language, layout)
            findings += PageStructureAudit.htmlLang(language, layout)
        }

        findings += ArticleCopyAudit.byteIdentical(layout, policy)
        return findings
    }
}
