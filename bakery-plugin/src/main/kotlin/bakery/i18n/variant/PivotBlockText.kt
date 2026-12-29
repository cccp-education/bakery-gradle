package bakery.i18n.variant

import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline

/**
 * CHE-BAKERY-EXTRACT US-7b — the plain text of a pivot block, used to locate a defect inside an
 * article without re-implementing the AsciiDoc parser.
 *
 * The block-checksum work state is keyed by the **index** of the block in the
 * pivot list, so the eviction must map a refusal to its block. The parser is
 * document-gradle's own (`AsciiDocParser`), the same one the pipeline runs: the
 * indices computed here are the keys the pipeline persisted.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object PivotBlockText {
    public fun of(block: PivotBlock): String =
        when (block) {
            is PivotBlock.Heading -> block.text
            is PivotBlock.Paragraph -> inline(block.inline)
            is PivotBlock.ListBlock -> block.items.joinToString("\n") { inline(it) }
            is PivotBlock.Table -> table(block)
            is PivotBlock.Admonition -> block.blocks.joinToString("\n") { of(it) }
            is PivotBlock.DescriptionList ->
                block.items.joinToString("\n") { inline(it.term) + "\n" + inline(it.definition) }
            is PivotBlock.Source -> block.header + "\n" + block.content
            is PivotBlock.BlockMacro -> "${block.name}::${block.target}[${block.attributes}]"
            PivotBlock.Hr -> ""
        }

    private fun table(block: PivotBlock.Table): String =
        (block.header + block.rows.flatten())
            .joinToString("\n") { cells -> cells.joinToString(" | ") { cell -> inlineText(cell) } }

    private fun inline(inlines: List<PivotInline>): String = inlines.joinToString(" ") { value -> inlineText(value) }

    private fun inlineText(value: PivotInline): String =
        when (value) {
            is PivotInline.Text -> value.text
            is PivotInline.Bold -> value.text
            is PivotInline.Code -> value.text
            is PivotInline.Link -> value.label
            PivotInline.LineBreak -> ""
        }
}
