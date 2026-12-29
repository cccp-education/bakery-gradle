package bakery.i18n.chrome

/**
 * CHE-BAKERY-EXTRACT US-2 — the shared, pure mechanics of an interface-chrome
 * rewrite, extracted from the cheroliv.com site so every consumer cannot diverge
 * on what "live markup" or "idempotent" means.
 *
 * A slot is a `name` plus an anchor regex whose group 1 is the label; the anchor
 * is found by *structure*, never by the label value, so a commented-out twin is
 * never touched and a converged chrome is a byte-identical no-op (Ink Economy
 * Law).
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object ChromeRewrite {
    public fun apply(
        template: String,
        slots: List<Pair<String, Regex>>,
        valueOf: (String) -> String,
    ): ChromeRewriteResult {
        if (template.isEmpty()) return ChromeRewriteResult(template, emptyList())

        var output = template
        val changed = mutableListOf<String>()

        for ((name, anchor) in slots) {
            val value = valueOf(name)
            val live = liveMask(output)
            val replaced = replaceFirstLive(output, live, anchor, value)
            if (replaced != output) {
                changed += name
                output = replaced
            }
        }

        return ChromeRewriteResult(output, changed)
    }

    /**
     * Replaces the anchor's captured group with [value] in the first **live**
     * match. Returns the text unchanged when no live match exists or the label
     * is already native.
     */
    private fun replaceFirstLive(
        text: String,
        live: BooleanArray,
        anchor: Regex,
        value: String,
    ): String {
        val match =
            anchor.findAll(text).firstOrNull { candidate ->
                val group = candidate.groups[1] ?: return@firstOrNull false
                live.getOrElse(group.range.first) { false }
            } ?: return text

        val group = match.groups[1]!!
        if (group.value == value) return text

        return text.substring(0, group.range.first) + value + text.substring(group.range.last + 1)
    }

    /**
     * A boolean per character: `true` when the position is live markup, `false`
     * inside a comment, `<script>` or `<style>` body.
     *
     * Public so a consumer's chrome wrapper (e.g. the contact-form legend) shares
     * the exact same definition of "live markup" instead of duplicating it.
     */
    public fun liveMask(template: String): BooleanArray {
        val live = BooleanArray(template.length) { true }
        val lower = template.lowercase()
        var index = 0

        while (index < template.length) {
            if (template.startsWith("<!--", index)) {
                val end = template.indexOf("-->", index + 4)
                val stop = if (end < 0) template.length else end + 3
                for (position in index until stop) live[position] = false
                index = stop
                continue
            }
            if (template[index] == '<') {
                val tagEnd = template.indexOf('>', index)
                if (tagEnd < 0) break
                val name = tagName(lower, index, tagEnd)
                if (name == "script" || name == "style") {
                    val closeStart = lower.indexOf("</$name", tagEnd + 1)
                    val closeEnd =
                        if (closeStart < 0) {
                            template.length
                        } else {
                            template.indexOf('>', closeStart).let { if (it < 0) template.length else it + 1 }
                        }
                    for (position in index until closeEnd) live[position] = false
                    index = closeEnd
                    continue
                }
                index = tagEnd + 1
                continue
            }
            index++
        }

        return live
    }

    private fun tagName(
        lower: String,
        tagStart: Int,
        tagEnd: Int,
    ): String {
        var cursor = tagStart + 1
        if (cursor < tagEnd && (lower[cursor] == '/' || lower[cursor] == '!' || lower[cursor] == '?')) {
            return ""
        }
        val nameStart = cursor
        while (cursor < tagEnd && (lower[cursor].isLetterOrDigit() || lower[cursor] == '-')) cursor++
        return lower.substring(nameStart, cursor)
    }
}

/**
 * CHE-BAKERY-EXTRACT US-2 — the result of one chrome rewrite pass.
 *
 * [changedSlots] is empty when the chrome is already native (Ink Economy Law: a
 * converged variant is a strict no-op).
 */
public data class ChromeRewriteResult(
    val output: String,
    val changedSlots: List<String>,
)
