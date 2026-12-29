package bakery.i18n.deploy

import bakery.i18n.variant.VariantLayout

/**
 * CHE-DEPLOY-MINCE (US-1) — the structural half of the deployment contract: a
 * variant must keep the footer template and its structural marker (the CI barrier
 * fails the build when the marker disappears).
 *
 * Ported verbatim from the cheroliv.com deployment contract (S-123).
 */
public object TemplatePresenceAudit {
    public fun structural(
        language: String,
        layout: VariantLayout,
        policy: DeploymentPolicy,
    ): List<DeploymentFinding> {
        val footer = layout.variant(language).resolve(policy.footerTemplatePath)
        if (!footer.exists()) {
            return listOf(DeploymentFinding(DeploymentDefect.MISSING_TEMPLATE, "$language/${policy.footerTemplatePath}"))
        }
        return if (!footer.readText().contains(policy.footerMarker)) {
            listOf(
                DeploymentFinding(
                    DeploymentDefect.STRUCTURAL_DRIFT,
                    "$language/${policy.footerTemplatePath} → ${policy.footerMarker}",
                ),
            )
        } else {
            emptyList()
        }
    }
}
