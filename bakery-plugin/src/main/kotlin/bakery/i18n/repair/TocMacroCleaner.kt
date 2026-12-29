package bakery.i18n.repair

import bakery.i18n.audit.RefusalCatalog

/**
 * CHE-DIAGRAM D2 / CHE-I18N-OUTPUT — removes the corrupted table-of-contents
 * lines a translation can leave beside the real macro.
 *
 * The model frequently translates `toc::[]` as an ordinary prose term
 * (`ٹوک:: []`, `tick:: []`, `indice:: []`, `目次:: []`…), sometimes with a model
 * sentinel as definition (`ٹک:: [No content to translate]`). AsciiDoc then
 * parses the stray line as a **description list**, which shifts every following
 * block index by one. The block delta preserves by index, so the misalignment
 * duplicates the `[plantuml]` blocks (measured S-083: 0103 `ur` 7 → 12,
 * 0113 2 → 4, 0119 4 → 8).
 *
 * This repair is deterministic and reference-aware:
 *  - a genuine `toc` macro (any spacing) is kept exactly once, only when the
 *    reference carries one;
 *  - any other `term:: [...]` line is dropped when its definition is empty or a
 *    model sentinel, unless the reference legitimately carries the same term (a
 *    real description list is preserved);
 *  - lines inside a delimited block (listing, literal, example, comment…) are
 *    never touched, so an AsciiDoc tutorial that shows `toc::[]` in a code
 *    block keeps its example.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object TocMacroCleaner {
    public fun clean(
        reference: String,
        variant: String,
    ): String {
        if (variant.isEmpty()) return variant
        val referenceScan = scan(reference)

        val output = mutableListOf<String>()
        var keptToc = false
        var delimiter: String? = null

        for (line in variant.lines()) {
            val trimmed = line.trim()
            val markedDelimiter = delimiterOf(trimmed)
            if (delimiter != null) {
                output += line
                if (markedDelimiter == delimiter) delimiter = null
                continue
            }
            if (markedDelimiter != null) {
                delimiter = markedDelimiter
                output += line
                continue
            }

            val term = termOf(trimmed)
            if (term == null) {
                output += line
                continue
            }

            if (term.word.equals(TOC, ignoreCase = true)) {
                if (referenceScan.hasToc && !keptToc) {
                    output += MACRO
                    keptToc = true
                }
                continue
            }

            if (term.word in referenceScan.terms) {
                output += line
            } else if (term.definition.isNotEmpty() && !isSentinel(term.definition)) {
                output += line
            }
        }

        return output.joinToString("\n")
    }

    private fun scan(text: String): Scan {
        val terms = mutableSetOf<String>()
        var hasToc = false
        var delimiter: String? = null
        for (line in text.lines()) {
            val trimmed = line.trim()
            val markedDelimiter = delimiterOf(trimmed)
            if (delimiter != null) {
                if (markedDelimiter == delimiter) delimiter = null
                continue
            }
            if (markedDelimiter != null) {
                delimiter = markedDelimiter
                continue
            }
            val term = termOf(trimmed) ?: continue
            if (term.word.equals(TOC, ignoreCase = true)) hasToc = true else terms += term.word
        }
        return Scan(terms, hasToc)
    }

    private fun isSentinel(definition: String): Boolean {
        if (definition.isEmpty()) return true
        if (definition.contains("</") || definition.contains("<think")) return true
        if (RefusalCatalog.containsRefusal(definition)) return true
        val inner =
            when {
                definition.startsWith("(") && definition.endsWith(")") -> definition.substring(1, definition.length - 1)
                definition.startsWith("[") && definition.endsWith("]") -> definition.substring(1, definition.length - 1)
                else -> return false
            }.trim()
        if (inner.isEmpty()) return true
        val lower = inner.lowercase()
        return SENTINELS.any(lower::contains)
    }

    private fun termOf(trimmed: String): Term? =
        TERM
            .matchEntire(trimmed)
            ?.let { match ->
                Term(
                    word = match.groupValues[1].trim(),
                    definition = match.groupValues[2].trim(),
                )
            }?.takeIf { it.word.isNotEmpty() }

    private fun delimiterOf(trimmed: String): String? = DELIMITER.matchEntire(trimmed)?.value

    private data class Term(
        val word: String,
        val definition: String,
    )

    private data class Scan(
        val terms: Set<String>,
        val hasToc: Boolean,
    )

    private const val TOC = "toc"
    private const val MACRO = "toc::[]"

    private val TERM = Regex("""^(.+?)\s*::\s*(.*)$""")
    private val DELIMITER = Regex("""^(?:-{4,}|\.{4,}|\+{4,}|/{4,}|={4,}|\*{4,}|_{4,}|\|={3,}|--)$""")
    private val SENTINELS =
        listOf(
            "no output",
            "no content",
            "no text to translate",
            "nothing to translate",
            "empty",
        )
}
