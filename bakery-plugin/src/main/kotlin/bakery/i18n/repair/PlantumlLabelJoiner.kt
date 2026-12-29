package bakery.i18n.repair

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — deterministic repair of a PlantUML label broken
 * by a raw line break.
 *
 * PlantUML requires the escape `\n` inside a quoted label; a raw newline makes the
 * block fail and asciidoctor-diagram degrades it to a literal listing (the
 * diagram disappears). The `[plantuml]` translation leaf escapes newlines
 * ([plantuml.boundary.PlantumlTranslationPortAdapter]), but a label *already*
 * broken across lines is no longer seen as a label by the classifier, so the
 * block is preserved and the defect stays frozen.
 *
 * The same corruption also hits **unquoted single-line notes**:
 * `note right: text\ncontinues…` becomes `note right: text` followed by a raw
 * continuation line. PlantUML only accepts a multi-line note as a
 * `note … / end note` block, so the continuation makes the diagram fail.
 *
 * Joining the wrapped lines back into one label with the `\n` escape is
 * deterministic — zero metered call (Ink Economy Law). Only the *body* of a
 * `[plantuml]` delimited block is inspected, so prose and other listings are
 * never touched.
 *
 * Safety: a block whose quote count is odd (a truly broken diagram, or a note
 * whose closing quote was lost) is left **byte-identical** — merging could
 * otherwise swallow the fence and the whole rest of the article. Never repair
 * what cannot be proven balanced. A note continuation is only joined when the
 * next line is not a recognisable PlantUML statement, so a valid note followed
 * by a sequence/activity line is never swallowed.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object PlantumlLabelJoiner {
    /** A `[plantuml]` / `[plantuml,name,svg]` block attribute header. */
    private val HEADER = Regex("""^\s*\[plantuml(\s*[,\]].*)?$""")

    /**
     * The AsciiDoc delimited-block fence: four or more dashes (`----`, listing)
     * or dots (`....`, literal).
     */
    private val FENCE = Regex("""^\s*[-.]{4,}\s*$""")

    public fun join(asciiDoc: String): String {
        val lines = asciiDoc.lines()
        val output = ArrayList<String>(lines.size)
        var armed = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            if (!armed) {
                if (HEADER.containsMatchIn(line)) armed = true
                output.add(line)
                index++
                continue
            }
            if (!FENCE.matches(line)) {
                // A header not followed by a fence is not a block.
                armed = false
                output.add(line)
                index++
                continue
            }
            val end = (index + 1 until lines.size).firstOrNull { FENCE.matches(lines[it]) } ?: lines.size
            output.add(line)
            output.addAll(repairBody(lines.subList(index + 1, end)))
            if (end < lines.size) output.add(lines[end])
            index = end + 1
            armed = false
        }
        return output.joinToString("\n")
    }

    private fun repairBody(body: List<String>): List<String> {
        if (body.isEmpty() || body.sumOf { line -> line.count { it == '"' } } % 2 != 0) return body
        return joinNoteContinuations(joinQuotedLabels(body))
    }

    private fun joinQuotedLabels(body: List<String>): List<String> {
        val repaired = ArrayList<String>(body.size)
        var index = 0
        while (index < body.size) {
            var merged = body[index]
            while (endsWithOpenQuote(merged) && index + 1 < body.size) {
                index++
                merged = "$merged\\n${body[index].trim()}"
            }
            repaired.add(merged)
            index++
        }
        return repaired
    }

    /**
     * Joins the raw continuation lines of an unquoted single-line `note …:` label.
     *
     * A `note right: text` is one physical line in PlantUML. When the translator
     * turns its `\n` escape into a real line break, the next line is prose that
     * no longer belongs to any PlantUML statement. Only such a line is joined;
     * a valid statement (`Render -> Navigateur: …`, `deactivate Render`, an
     * activity `:…;`, `end note`…) ends the note and is preserved.
     */
    private fun joinNoteContinuations(body: List<String>): List<String> {
        val repaired = ArrayList<String>(body.size)
        var index = 0
        while (index < body.size) {
            val line = body[index]
            if (isSingleLineNote(line) && index + 1 < body.size && isNoteContinuation(body[index + 1])) {
                val merged = StringBuilder(line)
                index++
                while (index < body.size && isNoteContinuation(body[index])) {
                    merged.append("\\n").append(body[index].trim())
                    index++
                }
                repaired.add(merged.toString())
            } else {
                repaired.add(line)
                index++
            }
        }
        return repaired
    }

    /** `note right: …`, `note left of X: …` — the single-line colon form. */
    private fun isSingleLineNote(line: String): Boolean = SINGLE_LINE_NOTE.containsMatchIn(line) && !line.contains("\\n")

    /**
     * A prose line that cannot be a PlantUML statement. Deliberately
     * conservative: anything that could be a statement is *not* joined.
     */
    private fun isNoteContinuation(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        if (STATEMENT_PREFIX.containsMatchIn(trimmed)) return false
        if (ARROW.containsMatchIn(trimmed)) return false
        if (trimmed.endsWith(";")) return false
        if (PARTICIPANT_DECLARATION.containsMatchIn(trimmed)) return false
        return true
    }

    /** True when the line leaves a double quote open (a raw newline inside a label). */
    private fun endsWithOpenQuote(line: String): Boolean {
        var open = false
        for (character in line) {
            if (character == '"') open = !open
        }
        return open
    }

    private val SINGLE_LINE_NOTE =
        Regex("""^\s*note\s+(left|right|top|bottom)?\s*(of\s+\S+\s*)?:\s*\S""")

    private val STATEMENT_PREFIX =
        Regex(
            """^\s*(@|start\b|stop\b|endif\b|else\b|if\s*[( ]|partition\b|note\b|end\s+note\b|end\b|""" +
                """title\b|skinparam\b|actor\b|participant\b|database\b|component\b|package\b|class\b|""" +
                """state\b|usecase\b|rectangle\b|node\b|folder\b|frame\b|cloud\b|queue\b|interface\b|""" +
                """boundary\b|control\b|entity\b|collections\b|artifact\b|card\b|storage\b|agent\b|""" +
                """return\b|deactivate\b|activate\b|destroy\b|create\b|[}:{}|])""",
        )

    private val ARROW = Regex("""(->|<-|--|\.\.>|<\.\.|\s\.\.\s|==)""")

    private val PARTICIPANT_DECLARATION = Regex("""^\s*[\w."'()\[\] -]+\s*:\s*\S""")
}
