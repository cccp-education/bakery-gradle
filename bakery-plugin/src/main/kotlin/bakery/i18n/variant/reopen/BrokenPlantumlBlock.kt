package bakery.i18n.variant.reopen

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — the pure signal that a translated
 * `[plantuml]` block carries a **broken label**.
 *
 * The PlantUML source of a valid block never contains a real line break inside a
 * quoted label — the label's newline must be the escape sequence `\n`. A
 * translation that returns a raw newline inside a quoted label makes PlantUML
 * fail (`Syntax Error?`), and asciidoctor-diagram then degrades the block to a
 * literal listing: the diagram disappears from the page.
 *
 * The detector is deliberately conservative and scoped to the *body* of a
 * `[plantuml]` delimited block: it tracks the double-quote state line by line and
 * reports a break the moment a quote is left open at the end of a line. It never
 * inspects prose outside the block, so a legitimately line-wrapped paragraph is
 * never reported.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object BrokenPlantumlBlock {
    /** A `[plantuml]` / `[plantuml,name,svg]` block attribute header. */
    private val HEADER = Regex("""^\s*\[plantuml(\s*[,\]].*)?$""")

    /**
     * The AsciiDoc delimited-block fence: four or more dashes (`----`, listing)
     * or dots (`....`, literal). The corpus delimits a `[plantuml]` block with
     * dots in some articles; accepting only dashes made the detector swallow the
     * *next* listing and flag its quoted HTML attributes as a broken label.
     */
    private val FENCE = Regex("""^\s*[-.]{4,}\s*$""")

    /**
     * True when [asciiDoc] contains at least one `[plantuml]` block whose body
     * leaves a double-quote open at the end of a line (a real newline inside a
     * quoted label).
     */
    public fun hasBrokenLabel(asciiDoc: String): Boolean {
        var armed = false
        var inBody = false
        for (line in asciiDoc.lineSequence()) {
            if (!inBody) {
                if (!armed && HEADER.containsMatchIn(line)) {
                    armed = true
                    continue
                }
                if (armed && FENCE.matches(line)) {
                    inBody = true
                    armed = false
                }
                continue
            }
            if (FENCE.matches(line)) {
                inBody = false
                continue
            }
            if (endsWithOpenQuote(line)) return true
        }
        return false
    }

    /** Scans a body line, returning true when the final quote state is "open". */
    private fun endsWithOpenQuote(line: String): Boolean {
        var open = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            // An escaped quote (`\"`) is part of the label, not a delimiter.
            if (char == '\\' && index + 1 < line.length) {
                index += 2
                continue
            }
            if (char == '"') open = !open
            index++
        }
        return open
    }
}
