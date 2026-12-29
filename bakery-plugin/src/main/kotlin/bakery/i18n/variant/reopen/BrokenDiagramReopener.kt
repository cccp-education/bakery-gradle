package bakery.i18n.variant.reopen

import bakery.i18n.variant.VariantLayout
import bakery.i18n.variant.VariantWorkState

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — evicts the variant articles whose
 * `[plantuml]` block was frozen *broken* so the next delta re-translates (and,
 * through the plantuml leaf, re-corrects) exactly them.
 *
 * The block delta (`document-gradle`) preserves a file whose source is
 * byte-unchanged and whose blocks are stored `TRANSLATED`. The 464 variants that
 * carry a raw newline inside a PlantUML label were translated before the
 * `escapeNewlines` fix (document 0.0.21, US-4-C), so they are frozen broken
 * forever: a re-run reports "0 à traduire" and the diagrams never converge.
 *
 * This is the diagram twin of [FrozenProseReopener] — same primitive (evict from
 * **both** the file-level and the block-level work state), a different predicate
 * ([BrokenPlantumlBlock]). The selection keeps the ink economy at file
 * granularity: only the measured broken variants are evicted; the healthy corpus
 * keeps its work state untouched.
 *
 * Pure-ish domain: I/O is limited to reading the corpus and deleting the frozen
 * work state; no Gradle, no LLM.
 */
public class BrokenDiagramReopener(
    private val layout: VariantLayout,
    private val referenceLanguage: String = "fr",
) {
    /** Reference-relative paths of [language] whose variant carries a broken label, sorted. */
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
                if (BrokenPlantumlBlock.hasBrokenLabel(variant.readText())) relative else null
            }.sorted()
            .toList()
    }

    /**
     * Evicts every broken article of [language] from both work-state stores and
     * returns the reopened relative paths, sorted.
     */
    public fun reopen(language: String): List<String> {
        val broken = scan(language)
        if (broken.isEmpty()) return emptyList()

        broken.forEach { relative ->
            VariantWorkState.evictBlockStore(layout.variant(language), relative)
        }

        VariantWorkState.evictFileEntries(layout.variant(language), broken.toSet())
        return broken
    }

    /**
     * **Surgical** eviction (S-073): (re)writes the block-checksum store of each
     * broken article from its **source** — every block `TRANSLATED`, the
     * `[plantuml]` leave(s) `PENDING` — and **leaves the file-level store intact**.
     * The next delta re-schedules each file (a `PENDING` block forces a retry) and
     * `BlockDelta` re-translates **only** the diagram block — the prose is preserved
     * (Ink Economy: one LLM call per diagram instead of the whole article).
     *
     * The work state is rebuilt from the source, so it is robust to a missing/stale store and
     * never calls a model. An article whose source exposes no `[plantuml]` index is
     * left untouched. Returns the reopened relative paths, sorted.
     *
     * **Structural safety (S-100)**: a structurally divergent variant must never be
     * pinned `PENDING` — the block delta aligns by index, so it would stay stuck
     * forever (measured `vi/0089`). Such articles are **neutralised** instead (all
     * blocks `TRANSLATED`, full re-translation deferred) exactly like
     * [IncompleteDiagramReopener.neutralizeDivergent].
     */
    public fun reopenBlocks(language: String): List<String> = reopenBlockState(language).reopened

    /** The surgical reopening outcome: reopened diagrams + neutralised divergents. */
    public fun reopenBlockState(language: String): BrokenReopenResult {
        val divergent = IncompleteDiagramReopener(layout, referenceLanguage).scan(language).divergent.toSet()
        val (neutralised, reopenable) = scan(language).partition { it in divergent }
        val variantDir = layout.variant(language)

        reopenable.forEach { relative ->
            val source = layout.referenceContent.resolve(relative).takeIf { it.isFile } ?: return@forEach
            VariantWorkState.pinDiagramBlocks(variantDir, relative, source.readText())
        }
        neutralised.forEach { relative ->
            val source = layout.referenceContent.resolve(relative).takeIf { it.isFile } ?: return@forEach
            // S-095 — an empty pending set writes every block TRANSLATED (the
            // documented neutral state); never arm a divergent article.
            VariantWorkState.neutralise(variantDir, relative, source.readText())
        }
        return BrokenReopenResult(reopenable.sorted(), neutralised.sorted())
    }
}

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — the surgical reopening outcome.
 *
 * @property reopened broken diagrams whose plantuml block was pinned `PENDING`
 * @property neutralised structurally divergent articles whose state is all
 *   `TRANSLATED` (full re-translation deferred, never a stuck `PENDING`)
 */
public data class BrokenReopenResult(
    val reopened: List<String>,
    val neutralised: List<String>,
)
