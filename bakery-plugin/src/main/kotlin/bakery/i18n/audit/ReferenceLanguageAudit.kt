package bakery.i18n.audit

import bakery.i18n.VisibleAttributeExtractor
import bakery.i18n.variant.VariantLayout

/**
 * CHE-SITE-MODELS US-9d-2 — the reference tree must not ship foreign interface
 * labels.
 *
 * A reference template carrying hardcoded foreign UI text (`Close`,
 * `Toggle navigation`, `RSS Feed`…) violates the language of the reference page
 * (WCAG 3.1.1) and every variant translated from it inherits the residue. It
 * also produced false positives in the value-level chrome contract: `en`
 * legitimately kept `Close` and was reported as an untranslated attribute.
 *
 * The rule matches **exact** visible runs and attribute values against a curated
 * list of interface labels — never a technology name, never a substring of
 * prose. The list is site data: the caller passes the labels it considers
 * residue (default: none).
 *
 * Pure domain: no I/O beyond reading the reference templates, no Gradle, no LLM.
 */
public object ReferenceLanguageAudit {
    public const val FOREIGN_LABEL: String = "reference-foreign-label"

    public fun audit(
        layout: VariantLayout,
        labels: Set<String> = emptySet(),
    ): List<AuditViolation> {
        if (labels.isEmpty()) return emptyList()

        val templates = layout.referenceTemplates
        if (!templates.exists()) return emptyList()

        return templates
            .walkTopDown()
            .filter { it.isFile && it.extension == "thyme" }
            .flatMap { template ->
                val relative = template.relativeTo(templates)
                val text = template.readText()
                val attributeValues = VisibleAttributeExtractor.extract(text).toSet()
                val visibleRuns =
                    VISIBLE_RUN
                        .findAll(text)
                        .map { it.groupValues[1].trim() }
                        .toSet()
                (attributeValues + visibleRuns)
                    .filter { it in labels }
                    .map { AuditViolation(FOREIGN_LABEL, "templates/${relative.path} → $it") }
            }.toList()
    }

    /** A text node between tags, used to match an *exact* interface label. */
    private val VISIBLE_RUN = Regex(">([^<>]+)<")
}
