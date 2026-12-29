package bakery.i18n.repair

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the translatable prose fragments of a PlantUML
 * block, extracted **without** the plantuml translation port (the caller only
 * needs to *inspect* a block, not to translate it).
 *
 * Covered surfaces: quoted labels (including `alt="…"` in the block header),
 * directives, single-line and block notes, sequence messages, activity labels,
 * state descriptions, use cases, mind-map nodes and legend cells. Code-only
 * fragments are returned too; the caller decides what is prose.
 *
 * Pure function: text in, fragments out. No I/O, no Gradle, no LLM.
 */
public object PlantumlProseFragmentExtractor {
    private val QUOTED = Regex("""\"([^\"\n]+)\"""")
    private val DIRECTIVE = Regex("""(?m)^\s*(?:title|header|footer|caption)\s+(.+?)\s*$""")
    private val NOTE_SINGLE = Regex("""(?m)^\s*note\b[^:\n]*:\s*(.+?)\s*$""")
    private val NOTE_BLOCK_START = Regex("""^\s*note\b(?!.*:).*$""")
    private val END_NOTE = Regex("""^\s*end\s*note\b""")
    private val SEQUENCE = Regex("""(?m)^\s*[^:\n]*?(?:->|<-|--|\.\.|==)[^:\n]*?:\s*(.+?)\s*$""")
    private val ACTIVITY = Regex("""(?m)^\s*:(.+?);\s*$""")
    private val STATE = Regex("""(?m)^\s*state\s+\S+\s*:\s*(.+?)\s*$""")
    private val USE_CASE_ACTOR = Regex("""^\s*:\s*([^:\n]+?)\s*:\s*(?:-->|->|\.\.>).*""")
    private val USE_CASE_LINE = Regex("""^\s*\([^)\n]+\)\s*(?:-->|->|\.\.>).*""")
    private val PARENTHESIZED = Regex("""\(([^)\n]+)\)""")
    private val MINDMAP_NODE = Regex("""^\s*\*+\s*(.+?)\s*$""")
    private val MINDMAP_START = Regex("""^\s*@start(?:mindmap|wbs)\b""")
    private val MINDMAP_END = Regex("""^\s*@end(?:mindmap|wbs)\b""")

    public fun of(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val found = mutableListOf<String>()
        QUOTED.findAll(text).forEach { found += it.groupValues[1] }
        DIRECTIVE.findAll(text).forEach { found += it.groupValues[1] }
        NOTE_SINGLE.findAll(text).forEach { found += it.groupValues[1] }
        SEQUENCE.findAll(text).forEach { found += it.groupValues[1] }
        ACTIVITY.findAll(text).forEach { found += it.groupValues[1] }
        STATE.findAll(text).forEach { found += it.groupValues[1] }

        var inNote = false
        val body = mutableListOf<String>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (inNote) {
                if (END_NOTE.containsMatchIn(trimmed)) {
                    if (body.isNotEmpty()) found += body.joinToString("\n")
                    body.clear()
                    inNote = false
                } else {
                    body += trimmed
                }
                continue
            }
            if (NOTE_BLOCK_START.matches(trimmed)) {
                inNote = true
                body.clear()
            }
        }
        if (inNote && body.isNotEmpty()) found += body.joinToString("\n")

        var inMindmap = false
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (MINDMAP_START.containsMatchIn(trimmed)) {
                inMindmap = true
                continue
            }
            if (inMindmap) {
                if (MINDMAP_END.containsMatchIn(trimmed)) {
                    inMindmap = false
                } else {
                    MINDMAP_NODE.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        found += it
                    }
                }
                continue
            }
            if (USE_CASE_ACTOR.containsMatchIn(trimmed)) {
                USE_CASE_ACTOR.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    found += it
                }
                PARENTHESIZED.findAll(line).forEach { match ->
                    match.groupValues[1]
                        .trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { found += it }
                }
                continue
            }
            if (USE_CASE_LINE.containsMatchIn(trimmed)) {
                PARENTHESIZED.findAll(line).forEach { match ->
                    match.groupValues[1]
                        .trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { found += it }
                }
            }
        }

        var inLegend = false
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("legend")) {
                inLegend = true
                continue
            }
            if (inLegend) {
                if (trimmed.startsWith("endlegend")) {
                    inLegend = false
                    continue
                }
                if ('|' in trimmed) {
                    trimmed
                        .split('|')
                        .map { it.trim().trimStart('=').trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { found += it }
                }
            }
        }

        return found.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}
