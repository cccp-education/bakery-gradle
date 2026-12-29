package bakery.tree

import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline
import education.cccp.document.translation.TextTranslatableClassifier

public data class Content(
    val pivot: PivotArticle,
) {
    public fun blocs(): List<PivotBlock> = pivot.blocks

    public fun inlineTexts(): List<PivotInline> = pivot.blocks.flatMap { inlineOf(it) }

    private fun inlineOf(block: PivotBlock): List<PivotInline> =
        when (block) {
            is PivotBlock.Paragraph -> block.inline
            is PivotBlock.ListBlock -> block.items.flatten()
            is PivotBlock.Table -> block.header.flatten() + block.rows.flatten().flatten()
            is PivotBlock.Admonition -> block.blocks.flatMap { inlineOf(it) }
            is PivotBlock.Heading -> emptyList()
            is PivotBlock.Source -> emptyList()
            is PivotBlock.Hr -> emptyList()
            is PivotBlock.DescriptionList -> block.items.flatMap { it.term + it.definition }
            is PivotBlock.BlockMacro -> emptyList()
        }

    public fun translatableSegments(): List<PivotInline> = inlineTexts().filter { it.translatable && TextTranslatableClassifier.isTranslatable(it.textValue()) }
}

private fun PivotInline.textValue(): String =
    when (this) {
        is PivotInline.Text -> text
        is PivotInline.Bold -> text
        is PivotInline.Code -> text
        is PivotInline.Link -> label
        is PivotInline.LineBreak -> "\n"
    }
