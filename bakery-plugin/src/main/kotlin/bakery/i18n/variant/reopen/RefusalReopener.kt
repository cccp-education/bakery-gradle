package bakery.i18n.variant.reopen

import bakery.i18n.audit.RefusalCatalog
import bakery.i18n.variant.PivotBlockText
import bakery.i18n.variant.VariantLayout
import bakery.i18n.variant.VariantWorkState
import education.cccp.document.translation.AsciiDocParser

/**
 * CHE-REFUSAL-REPAIR (S-080) — evicts the variant articles that carry an LLM
 * refusal so the next delta re-translates exactly them.
 *
 * The block delta preserves a file whose source is byte-unchanged and whose
 * blocks are stored `TRANSLATED`. A refusal sentence written by the model in
 * place of a fragment is therefore **frozen for ever**: `S-078` measured 330
 * articles (21 languages) carrying one, and the whole-artifact gate documents
 * them without ever repairing them.
 *
 * Same primitive as [FrozenProseReopener] and [BrokenDiagramReopener] (evict from
 * **both** the file-level and the block-level work state), a different predicate:
 * [RefusalCatalog] — the very detector the artifact gate uses, so the reopening
 * and the measurement can never diverge. The work-state mechanics live once in
 * [VariantWorkState] (CHE-BAKERY-EXTRACT US-7b).
 *
 * Selection is at file granularity (Ink Economy): only the measured articles are
 * evicted; the healthy corpus keeps its work state untouched.
 */
public class RefusalReopener(
    private val layout: VariantLayout,
) {
    /** Reference-relative paths of [language] whose variant carries a refusal, sorted. */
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
                if (carriesRefusal(reference.readText(), variant.readText())) relative else null
            }.sorted()
            .toList()
    }

    /**
     * The **source** block indices carrying a refusal, per relative path.
     *
     * The refusal lives in a translated block: the variant is parsed with
     * document-gradle's own parser, each block is flattened, and the indices whose
     * text carries a refusal (differential, like the gate) are reopened. Indices
     * align with the source article the delta hashed, so a single refusal costs a
     * **block** re-translation, never the whole article.
     */
    public fun scanBlocks(language: String): Map<String, Set<Int>> {
        val referenceDir = layout.referenceContent
        val variantDir = layout.content(language)
        if (!referenceDir.isDirectory || !variantDir.isDirectory) return emptyMap()

        return referenceDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .mapNotNull { reference ->
                val relative = reference.relativeTo(referenceDir).path
                if (VariantWorkState.isExcluded(relative)) return@mapNotNull null
                val variant = variantDir.resolve(relative)
                if (!variant.isFile) return@mapNotNull null

                val sourceArticle = AsciiDocParser().parse(reference.readText())
                val variantArticle = AsciiDocParser().parse(variant.readText())
                if (sourceArticle.blocks.size != variantArticle.blocks.size) return@mapNotNull null

                val pending =
                    variantArticle.blocks
                        .mapIndexedNotNull { index, block ->
                            val text = PivotBlockText.of(block)
                            val source = PivotBlockText.of(sourceArticle.blocks[index])
                            if (RefusalCatalog.containsRefusal(text) && !RefusalCatalog.containsRefusal(source)) index else null
                        }.toSet()
                if (pending.isEmpty()) null else relative to pending
            }.toMap()
    }

    /**
     * Evicts every refusing article of [language] and returns the reopened relative
     * paths, sorted. Block-level when the article structure aligns (the rule), whole
     * article when it does not (a corrupted variant must still be retried).
     */
    public fun reopen(language: String): List<String> {
        val refusing = scan(language)
        if (refusing.isEmpty()) return emptyList()

        val blocks = scanBlocks(language)
        val variantDir = layout.variant(language)

        refusing.forEach { relative ->
            val pending = blocks[relative]
            val source = layout.referenceContent.resolve(relative)
            if (pending != null && source.isFile) {
                VariantWorkState.pinPending(variantDir, relative, source.readText(), pending)
            } else {
                VariantWorkState.evictBlockStore(variantDir, relative)
            }
        }
        // The file-level store must be evicted for every reopened article: it is the
        // gate that decides whether the delta looks at the block store at all.
        VariantWorkState.evictFileEntries(variantDir, refusing.toSet())
        return refusing
    }

    /**
     * Differential, exactly like the artifact gate: a refusal the French
     * reference carries too is a quotation, not a translation failure.
     */
    private fun carriesRefusal(
        reference: String,
        variant: String,
    ): Boolean = RefusalCatalog.containsRefusal(variant) && !RefusalCatalog.containsRefusal(reference)
}
