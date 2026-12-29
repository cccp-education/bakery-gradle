package bakery.i18n.variant

import education.cccp.document.translation.AsciiDocParser
import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock

/**
 * CHE-BAKERY-EXTRACT US-7b — locates the `[plantuml]` block indices of a
 * source article.
 *
 * The block-checksum work state (`.bakery-block-checksums/<rel>.checksums`) is keyed
 * by the **index** of the block in the pivot block list. To re-translate *only* a
 * diagram — and never the prose — the eviction must know which indices are the
 * `[plantuml]` leaves. This object reuses document-gradle's own [AsciiDocParser]
 * (the exact parser the translation pipeline runs), so the computed indices match
 * the keys the pipeline persisted.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object PlantumlBlockLocator {
    /** Indices of the `[plantuml]` `Source` blocks of [asciiDoc], in document order. */
    public fun indicesIn(asciiDoc: String): Set<Int> = indicesIn(AsciiDocParser().parse(asciiDoc))

    /** Indices of the `[plantuml]` `Source` blocks of an already-parsed [article]. */
    public fun indicesIn(article: PivotArticle): Set<Int> =
        article.blocks
            .withIndex()
            .filter { (_, block) -> block is PivotBlock.Source && isPlantuml(block) }
            .map { it.index }
            .toSet()

    private fun isPlantuml(block: PivotBlock.Source): Boolean = block.language.equals(PLANTUML, ignoreCase = true)

    private const val PLANTUML = "plantuml"
}
