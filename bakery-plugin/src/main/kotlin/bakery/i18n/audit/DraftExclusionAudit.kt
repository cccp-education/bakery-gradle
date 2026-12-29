package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — one audit finding: a stable contract kind plus a
 * human-readable detail.
 */
public data class AuditViolation(
    val kind: String,
    val detail: String,
)

/**
 * CHE-SITE-MODELS US-9d-2 — the unified i18n layout is guarded, not just
 * documented.
 *
 * Two rules, both on the co-located base:
 *
 *   - drafts are never translated nor deployed: no
 *     `{bake}/i18n/{lang}/content/draft/` (JBake would render it, silently
 *     publishing drafts under the `draft/` URL prefix);
 *   - the pre-unification sidecar trees (`i18n/`, `content-i18n/`) must not
 *     reappear at the project root — their resurrection duplicates assets and
 *     drifts content.
 *
 * The forbidden legacy trees stay site data: the caller passes the roots it
 * wants guarded (default: none).
 *
 * Pure domain over the filesystem: no LLM, no Gradle, no network.
 */
public object DraftExclusionAudit {
    public const val DEPLOYED_DRAFT: String = "deployed-draft"
    public const val LEGACY_TREE: String = "legacy-i18n-tree"

    public fun audit(
        layout: VariantLayout,
        languages: List<String>,
        referenceLanguage: String,
        legacyTrees: List<File> = emptyList(),
    ): List<AuditViolation> {
        val violations = mutableListOf<AuditViolation>()

        legacyTrees.forEach { violations += AuditViolation(LEGACY_TREE, it.name) }

        languages
            .filter { it != referenceLanguage }
            .forEach { language ->
                adocUnder(layout.content(language).resolve("draft"), layout.variant(language))
                    .forEach { violations += AuditViolation(DEPLOYED_DRAFT, "$language/$it") }
            }

        return violations
    }

    private fun adocUnder(
        root: File,
        relativeTo: File,
    ): List<String> {
        if (!root.exists()) return emptyList()
        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .map { it.relativeTo(relativeTo).path }
            .toList()
    }
}
