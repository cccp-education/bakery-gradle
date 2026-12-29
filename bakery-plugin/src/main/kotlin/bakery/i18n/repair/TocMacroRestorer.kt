package bakery.i18n.repair

/**
 * CHE-I18N-OUTPUT P0.3 (S-081) — restores the `toc::[]` macro the translator
 * deleted.
 *
 * The artifact gate measures **378** variants whose reference carries `toc::[]`
 * and whose variant does not: the model drops the macro (it is not prose), so the
 * table of contents disappears from the published page. Re-translating the
 * article would burn the metered budget (and the delta would not even schedule
 * it, see `RefusalReopener`); the repair is deterministic.
 *
 * Placement is the only structural decision: the macro belongs **before the first
 * section**, where the reference carries it. A variant without a section (a
 * fragment) gets it appended. A variant that already carries the macro is left
 * byte-identical — the repair is idempotent.
 *
 * Pure value object: no I/O, no Gradle, no LLM.
 */
public object TocMacroRestorer {
    public const val MACRO: String = "toc::[]"

    /** [variant] with the missing table-of-contents macro restored from [reference]. */
    public fun restore(
        reference: String,
        variant: String,
    ): String {
        if (variant.isEmpty()) return variant
        if (!carriesMacro(reference) || carriesMacro(variant)) return variant

        val lines = variant.lines().toMutableList()
        val firstSection = lines.indexOfFirst { isLevelTwoHeading(it) }
        val insertAt = if (firstSection >= 0) firstSection else lines.size

        val block = mutableListOf<String>()
        if (insertAt > 0 && lines[insertAt - 1].isNotBlank()) block += ""
        block += MACRO
        if (insertAt < lines.size && lines[insertAt].isNotBlank()) block += ""
        lines.addAll(insertAt, block)
        return lines.joinToString("\n")
    }

    private fun carriesMacro(text: String): Boolean = text.lineSequence().any { it.trim() == MACRO }

    private fun isLevelTwoHeading(line: String): Boolean = line.startsWith("== ") || line == "=="
}
