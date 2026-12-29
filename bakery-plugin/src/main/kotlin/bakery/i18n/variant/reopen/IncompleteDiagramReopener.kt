package bakery.i18n.variant.reopen

import bakery.i18n.variant.VariantLayout
import bakery.i18n.variant.VariantWorkState
import education.cccp.document.translation.AsciiDocParser
import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock

/**
 * CHE-I18N-TREE / PLT-TERM-PROTECTION — evicts the variant `[plantuml]` blocks
 * whose prose is still (partially) French, so the next delta re-translates them
 * with the term-protected port.
 *
 * The block store only knows `TRANSLATED`; it cannot tell a good translation from
 * a label left in French. This reopener compares each source diagram with its
 * variant counterpart (same order of `[plantuml]` blocks) through
 * [DiagramFrenchResidue], then rewrites the block-checksum store with **only the
 * incomplete diagram indices** `PENDING` — the prose blocks stay `TRANSLATED`
 * (Ink Economy: one LLM call per diagram, never the article).
 *
 * **Structural safety (S-083)**: the document delta preserves blocks **by index**.
 * When the variant block count differs from the source (a truncated article or a
 * stray line), marking a source diagram index would make the delta write the
 * translated diagram at the wrong position and duplicate it (measured: 0103 `ur`
 * 7 → 12). Such an article is reported as **divergent** and is never reopened; it
 * needs a full re-translation (missing variant + store) before any delta.
 *
 * Pure-ish domain: I/O limited to reading the corpus and writing the work state;
 * no Gradle, no LLM.
 */
public class IncompleteDiagramReopener(
    private val layout: VariantLayout,
    private val referenceLanguage: String = "fr",
) {
    /**
     * The result of one language scan: the incomplete diagrams to reopen and the
     * structurally divergent articles that must be rebuilt before any delta.
     */
    public fun scan(language: String): DiagramReopenScan {
        val referenceDir = layout.referenceContent
        val variantDir = layout.content(language)
        if (!referenceDir.isDirectory || !variantDir.isDirectory) {
            return DiagramReopenScan(emptyMap(), emptyList())
        }

        val incomplete = linkedMapOf<String, Set<Int>>()
        val divergent = mutableListOf<String>()

        referenceDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .forEach { reference ->
                val relative = reference.relativeTo(referenceDir).path
                if (VariantWorkState.isExcluded(relative)) return@forEach
                val variant = variantDir.resolve(relative)
                if (!variant.isFile) return@forEach

                val sourceArticle = parser.parse(reference.readText())
                val variantArticle = parser.parse(variant.readText())
                // S-094 — a same *count* is not enough: the document delta rewrites
                // by **index**, so a variant with the same number of blocks but a
                // different kind sequence (e.g. two extra `[plantuml]` and two
                // fewer paragraphs) silently loses diagram blocks on retranslation
                // (measured 0111 9→7, 0105 17→15). Compare the structure signature.
                if (structureSignature(sourceArticle) != structureSignature(variantArticle)) {
                    divergent += relative
                    return@forEach
                }

                val sourceDiagrams = diagramsOf(sourceArticle)
                if (sourceDiagrams.isEmpty()) return@forEach
                val variantDiagrams = diagramsOf(variantArticle)

                val pending =
                    sourceDiagrams
                        .mapIndexedNotNull { order, source ->
                            val variantBlock = variantDiagrams.getOrNull(order)
                            if (variantBlock == null) {
                                source.index
                            } else if (bakery.i18n.audit.PlantumlFrenchResidue.hasResidue(
                                    sourceText = source.text,
                                    variantText = variantBlock.text,
                                    language = language,
                                    referenceLanguage = referenceLanguage,
                                )
                            ) {
                                source.index
                            } else {
                                null
                            }
                        }.toSet()
                if (pending.isNotEmpty()) incomplete[relative] = pending
            }

        return DiagramReopenScan(incomplete.toMap(), divergent.sorted())
    }

    /**
     * Relative paths of [language] with at least one incomplete diagram, mapped to
     * the **source** block indices to reopen.
     */
    public fun scanDetailed(language: String): Map<String, Set<Int>> = scan(language).incomplete

    /** Relative paths of [language] with at least one incomplete diagram, sorted. */
    public fun scanIncomplete(language: String): List<String> = scan(language).incomplete.keys.sorted()

    /** Relative paths of [language] whose block structure diverges from the source. */
    public fun divergent(language: String): List<String> = scan(language).divergent

    /**
     * Reopens the incomplete diagram blocks of [language] and returns the changed
     * relative paths, sorted.
     */
    public fun reopen(language: String): List<String> {
        val detailed = scanDetailed(language)
        val variantDir = layout.variant(language)
        detailed.forEach { (relative, pending) ->
            val source = layout.referenceContent.resolve(relative)
            VariantWorkState.pinPending(variantDir, relative, source.readText(), pending)
        }
        return detailed.keys.sorted()
    }

    /**
     * Neutralises the work state of every [language] article whose block structure
     * diverges from the source: the store is rewritten with **all blocks
     * `TRANSLATED`**, so a stale `PENDING` (or a missing store) can never schedule a
     * delta that would write a translated block at the wrong index. The article is
     * left untouched until a full re-translation (delete the variant + its store).
     */
    public fun neutralizeDivergent(language: String): List<String> {
        val divergent = scan(language).divergent
        val variantDir = layout.variant(language)
        divergent.forEach { relative ->
            val source = layout.referenceContent.resolve(relative)
            if (!source.isFile) return@forEach
            // S-095 — `synthesize(source)` pins every *diagram* PENDING (that is
            // its reprise contract), so it re-armed the divergent articles instead
            // of neutralising them. The neutral state writes every block
            // TRANSLATED.
            VariantWorkState.neutralise(variantDir, relative, source.readText())
        }
        return divergent
    }

    /**
     * The kind sequence of the article blocks — the delta aligns blocks by index,
     * so two articles are interchangeable only when their signatures are equal.
     */
    private fun structureSignature(article: PivotArticle): List<String> =
        article.blocks.map { block ->
            when (block) {
                is PivotBlock.Heading -> "heading:${block.level}"
                is PivotBlock.Paragraph -> "paragraph"
                is PivotBlock.ListBlock -> "list:${block.ordered}"
                is PivotBlock.Table -> "table"
                is PivotBlock.Admonition -> "admonition:${block.kind}"
                is PivotBlock.Source -> "source:${block.language.lowercase()}"
                is PivotBlock.DescriptionList -> "description-list"
                is PivotBlock.BlockMacro -> "block-macro:${block.name}"
                PivotBlock.Hr -> "hr"
            }
        }

    private fun diagramsOf(article: PivotArticle): List<DiagramBlock> =
        article.blocks
            .withIndex()
            .filter { (_, block) -> block is PivotBlock.Source && isPlantuml(block) }
            .map { (index, block) ->
                val source = block as PivotBlock.Source
                DiagramBlock(index, source.header + "\n" + source.content)
            }

    private fun isPlantuml(block: PivotBlock): Boolean = block is PivotBlock.Source && block.language.equals(PLANTUML, ignoreCase = true)

    private data class DiagramBlock(
        val index: Int,
        val text: String,
    )

    private val parser = AsciiDocParser()

    private companion object {
        const val PLANTUML = "plantuml"
    }
}

/**
 * The outcome of one [IncompleteDiagramReopener.scan].
 *
 * @property incomplete relative path → source block indices to mark `PENDING`
 * @property divergent relative paths whose block count differs from the source
 */
public data class DiagramReopenScan(
    val incomplete: Map<String, Set<Int>>,
    val divergent: List<String>,
)
