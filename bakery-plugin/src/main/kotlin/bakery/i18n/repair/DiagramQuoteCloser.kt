package bakery.i18n.repair

/**
 * CHE-DIAGRAM D2 — deterministic repair of a `[plantuml]` label whose quote
 * structure the translation broke.
 *
 * Two opposite defects are observed in the corpus:
 *
 *  - the provider **drops** the closing quote of a quoted label (`"83px`): the
 *    source block carries quotes, the variant has one fewer → close the open
 *    quote at the end of the line;
 *  - the provider **introduces** a stray quote where the source has none
 *    (`:**Cloud GPU H100 spot** ($1.38–3/h)` → `:Cloud GPU H100 spot"
 *    ($1.38–3/h)`): the source block is quote-free → remove the stray quotes,
 *    never append a second one (that produced `;"` and still degraded the bake).
 *
 * [PlantumlLabelJoiner] deliberately refuses an odd-quote block (merging could
 * swallow the fence), so the defect stays frozen forever without this step. The
 * repair is deterministic, idempotent, scoped to the *body* of a `[plantuml]`
 * block (escaped quotes `\"` and balanced lines are preserved), and needs no LLM.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object DiagramQuoteCloser {
    /** A `[plantuml]` / `[plantuml,name,svg]` block attribute header. */
    private val HEADER = Regex("""^\s*\[plantuml(\s*[,\]].*)?$""")

    /**
     * The AsciiDoc delimited-block fence: four or more dashes (`----`, listing)
     * or dots (`....`, literal), mirroring `BrokenPlantumlBlock`.
     */
    private val FENCE = Regex("""^\s*[-.]{4,}\s*$""")

    /**
     * Repairs [variant] against [source] (both full articles): block by block, a
     * dropped quote is closed when the source block carries quotes; a stray quote
     * is removed when the source block has none.
     */
    public fun closeOpenQuotes(
        source: String,
        variant: String,
    ): String {
        val sourceBodies = plantumlBodies(source.lines())
        val lines = variant.lines()
        // A structurally divergent variant (different number of diagrams) cannot
        // be paired by block order: never touch it (full re-translation owns it).
        if (sourceBodies.size != plantumlBodies(lines).size) return variant
        val output = ArrayList<String>(lines.size)
        var armed = false
        var inBody = false
        var blockIndex = -1
        for (line in lines) {
            if (!inBody) {
                if (!armed && HEADER.containsMatchIn(line)) {
                    armed = true
                } else if (armed && FENCE.matches(line)) {
                    inBody = true
                    armed = false
                    blockIndex++
                }
                output.add(line)
                continue
            }
            if (FENCE.matches(line)) {
                inBody = false
                output.add(line)
                continue
            }
            if (!endsWithOpenQuote(line)) {
                output.add(line)
                continue
            }
            val sourceHasQuotes = sourceBodies.getOrNull(blockIndex)?.any { containsUnescapedQuote(it) } ?: true
            output.add(if (sourceHasQuotes) "$line\"" else removeUnescapedQuotes(line))
        }
        return output.joinToString("\n")
    }

    /** Append-only repair (used by unit tests and callers without a source). */
    public fun closeOpenQuotes(asciiDoc: String): String = closeOpenQuotes(asciiDoc, asciiDoc)

    /** The body lines of every `[plantuml]` block of [lines], in document order. */
    private fun plantumlBodies(lines: List<String>): List<List<String>> {
        val bodies = mutableListOf<List<String>>()
        var armed = false
        var inBody = false
        var current = mutableListOf<String>()
        for (line in lines) {
            if (!inBody) {
                if (!armed && HEADER.containsMatchIn(line)) {
                    armed = true
                } else if (armed && FENCE.matches(line)) {
                    inBody = true
                    armed = false
                    current = mutableListOf()
                }
                continue
            }
            if (FENCE.matches(line)) {
                inBody = false
                bodies.add(current)
                continue
            }
            current.add(line)
        }
        return bodies
    }

    /**
     * Scans a body line, returning true when an **unescaped** double quote is
     * still open at the end of the line.
     */
    private fun endsWithOpenQuote(line: String): Boolean {
        var open = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (char == '\\' && index + 1 < line.length) {
                index += 2
                continue
            }
            if (char == '"') open = !open
            index++
        }
        return open
    }

    private fun containsUnescapedQuote(line: String): Boolean {
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (char == '\\' && index + 1 < line.length) {
                index += 2
                continue
            }
            if (char == '"') return true
            index++
        }
        return false
    }

    private fun removeUnescapedQuotes(line: String): String {
        val output = StringBuilder(line.length)
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (char == '\\' && index + 1 < line.length) {
                output.append(char).append(line[index + 1])
                index += 2
                continue
            }
            if (char != '"') output.append(char)
            index++
        }
        return output.toString()
    }
}
