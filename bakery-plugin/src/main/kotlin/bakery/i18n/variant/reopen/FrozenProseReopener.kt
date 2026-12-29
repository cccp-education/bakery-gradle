package bakery.i18n.variant.reopen

import bakery.i18n.audit.ArticleProseExtractor
import bakery.i18n.variant.VariantLayout
import bakery.i18n.variant.VariantWorkState

/**
 * CHE-I18N-22 US-9 — reopens frozen French prose so the next delta re-translates it.
 *
 * The block delta (`document-gradle`) preserves a block whose source hash is
 * unchanged *and* whose stored status is `TRANSLATED`. The historical corpus was
 * translated before the DOC-TRANSLATE-RESILIENCE fix (S-063), so a block that
 * silently kept the French source is stored `TRANSLATED` — frozen forever. The
 * S-063 fix only stops *new* failures from being frozen; without this enabler a
 * re-run reports "0 à traduire" and the residue never converges.
 *
 * This is the same primitive as [bakery.i18n.repair.CorruptedTranslationPurger], generalised from
 * "reference leak" to "reference prose still verbatim": an article that still
 * carries a reference paragraph (prose-aware, [ArticleProseExtractor]) is evicted
 * from **both** work-state stores —
 *
 *  - the file-level store `.bakery-checksums.properties` so the bakery delta
 *    schedules the file again (otherwise the file gate preserves it);
 *  - the block-level store `.bakery-block-checksums/<rel>.checksums` so every
 *    block is recomputed (otherwise the unchanged blocks are preserved and the
 *    file is only partially repaired).
 *
 * Removing the block store is sufficient (a missing store makes every block
 * `PENDING`); evicting the file entry is required too (the file gate runs first).
 *
 * Pure-ish domain: I/O is limited to reading the corpus and deleting the frozen
 * work state; no Gradle, no LLM.
 */
public class FrozenProseReopener(
    private val layout: VariantLayout,
) {
    /** Reference-relative paths of [language] still carrying frozen French prose, sorted. */
    public fun scan(language: String): List<String> {
        val referenceDir = layout.referenceContent
        val variantDir = layout.content(language)
        if (!referenceDir.isDirectory || !variantDir.isDirectory) return emptyList()

        return referenceDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .mapNotNull { reference ->
                val relative = reference.relativeTo(referenceDir).path
                if (VariantWorkState.isExcluded(relative)) return@mapNotNull null
                val variant = variantDir.resolve(relative)
                if (!variant.isFile) return@mapNotNull null
                if (isFrozen(reference.readText(), variant.readText())) relative else null
            }.sorted()
            .toList()
    }

    /**
     * Evicts every frozen article of [language] from both work-state stores and
     * returns the reopened relative paths, sorted.
     */
    public fun reopen(language: String): List<String> {
        val frozen = scan(language)
        if (frozen.isEmpty()) return emptyList()

        val variantDir = layout.variant(language)
        frozen.forEach { relative ->
            VariantWorkState.evictBlockStore(variantDir, relative)
        }

        VariantWorkState.evictFileEntries(variantDir, frozen.toSet())
        return frozen
    }

    /**
     * A variant article is frozen when it still carries at least one reference
     * paragraph verbatim. Mirrors the deployment contract's article rule so the
     * reopening and the guard can never diverge (single rule, single predicate).
     */
    private fun isFrozen(
        reference: String,
        variant: String,
    ): Boolean = ArticleProseExtractor.carriedParagraphs(reference, variant).isNotEmpty()
}
