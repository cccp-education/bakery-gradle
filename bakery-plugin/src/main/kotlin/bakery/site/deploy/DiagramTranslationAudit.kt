package bakery.site.deploy

import bakery.i18n.variant.VariantLayout
import bakery.i18n.variant.reopen.IncompleteDiagramReopener

/**
 * SS-7-7 — the diagram-leaf view of the translation tree.
 *
 * The blank-diagram guard measures the **rendering** (an SVG that cannot paint,
 * `@startuml` left as a listing). It cannot see a diagram that renders perfectly
 * but still carries untranslated prose. [IncompleteDiagramReopener] measures that
 * residue, and this audit promotes its result into [SiteViolation]s so the unified
 * tree reports the `diagrams (plantuml)` node as **PENDING** (untranslated leaves)
 * and the `articles (document)` node as **BROKEN** for structurally divergent
 * variants.
 *
 * This is a **measurement**, not a deployment gate: it feeds the translation tree
 * report, never the blocking verdict.
 */
public object DiagramTranslationAudit {
    public const val DIAGRAM_UNTRANSLATED: String = "diagram-untranslated"
    public const val DIAGRAM_STRUCTURAL_DIVERGENCE: String = "diagram-structural-divergence"

    public fun violations(
        layout: VariantLayout,
        languages: List<String>,
        referenceLanguage: String,
    ): List<SiteViolation> {
        val violations = mutableListOf<SiteViolation>()
        languages
            .filter { it != referenceLanguage }
            .sorted()
            .forEach { language ->
                val scan = IncompleteDiagramReopener(layout, referenceLanguage).scan(language)
                scan.incomplete.forEach { (path, indices) ->
                    violations +=
                        SiteViolation(
                            DIAGRAM_UNTRANSLATED,
                            "$language/$path -> ${indices.sorted().joinToString(",")}",
                        )
                }
                scan.divergent.forEach { path ->
                    violations += SiteViolation(DIAGRAM_STRUCTURAL_DIVERGENCE, "$language/$path")
                }
            }
        return violations
    }
}
