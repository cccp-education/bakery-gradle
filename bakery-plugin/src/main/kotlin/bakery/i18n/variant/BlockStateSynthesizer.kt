package bakery.i18n.variant

import education.cccp.document.translation.AsciiDocParser
import education.cccp.document.translation.delta.BlockChecksum

/**
 * CHE-BAKERY-EXTRACT US-7b — synthesizes the block-checksum work state of
 * an article so that **only** its `[plantuml]` block(s) are scheduled for
 * re-translation.
 *
 * The delta preserves a block whose source hash is unchanged **and** whose stored
 * status is `TRANSLATED`; a block stored `PENDING` is re-translated (a
 * DOC-TRANSLATE-RESILIENCE retry). This object writes the work state exactly as the
 * pipeline would after a full translation — every block `TRANSLATED` — except the
 * diagram leaves, marked `PENDING` — using the **same** parser
 * ([AsciiDocParser]) and the **same** hash function ([BlockChecksum.computeForBlocks])
 * as document-gradle. The next `migrateContentI18n` therefore re-translates the
 * diagram only and preserves the prose (Ink Economy).
 *
 * Because it reconstructs the state from the source, it is robust to a missing or
 * stale store — and it never calls a model.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object BlockStateSynthesizer {
    /** The `.checksums` file body (`idx=hash:STATUS`) pinning the diagrams to `PENDING`. */
    public fun synthesize(asciiDoc: String): String {
        val article = AsciiDocParser().parse(asciiDoc)
        return synthesize(article, PlantumlBlockLocator.indicesIn(article), restrictToDiagrams = false)
    }

    /**
     * The `.checksums` file body pinning **only** the diagram indices in
     * [pendingDiagramIndices] to `PENDING`; every other block stays `TRANSLATED`.
     * Used to re-translate only some diagram blocks
     * without touching the prose.
     */
    public fun synthesize(
        asciiDoc: String,
        pendingDiagramIndices: Set<Int>,
    ): String = synthesize(AsciiDocParser().parse(asciiDoc), pendingDiagramIndices)

    /**
     * The `.checksums` body pinning **any** block index of [asciiDoc] to `PENDING`
     * (a refusal or any other measured defect): the hashes are those of the **source**, the
     * same ones the delta persisted, so the next run re-translates exactly those
     * blocks and preserves the rest (Ink Economy).
     */
    public fun synthesizePausing(
        asciiDoc: String,
        pendingIndices: Set<Int>,
    ): String = synthesize(AsciiDocParser().parse(asciiDoc), pendingIndices, restrictToDiagrams = false)

    private fun synthesize(
        article: education.cccp.document.translation.PivotArticle,
        pendingIndices: Set<Int>,
        restrictToDiagrams: Boolean = true,
    ): String {
        val diagramIndices = if (restrictToDiagrams) PlantumlBlockLocator.indicesIn(article) else emptySet()
        return BlockChecksum
            .computeForBlocks(article.blocks)
            .entries
            .joinToString("\n", postfix = "\n") { (index, hash) ->
                val blockIndex = index.toIntOrNull()
                val status =
                    if (blockIndex in pendingIndices && (!restrictToDiagrams || blockIndex in diagramIndices)) "PENDING" else "TRANSLATED"
                "$index=$hash:$status"
            }
    }
}
