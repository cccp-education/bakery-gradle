package bakery.i18n.repair

/**
 * CHE-I18N-ARTICLE-LOCALE — removes the LLM meta-comment sentinels frozen in the
 * translated body.
 *
 * The historical batches answered some fragments with the model's own machinery
 * (`(Note: Since no French text was provided…)`, `(no output)`), and the result
 * was frozen as `TRANSLATED`, so the delta never picks it up. Re-translating a
 * whole article to delete one sentence is not eligible (Ink Economy Law): the
 * sentinel is a *model artifact*, not content, and the repair is deterministic.
 *
 * Source-aware: a marker the reference legitimately carries is never removed —
 * an article that documents `(no output)` keeps its example.
 *
 * The parenthesis matching is balanced: a sentinel may carry a nested
 * parenthesis (`… leading space(s) around …`), which a naive regex would cut in
 * the middle and leave a stray `)`.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public class LlmSentinelStripper {
    public fun strip(
        text: String,
        source: String,
    ): String {
        if (text.isEmpty() || '(' !in text) return text
        val out = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val start = text.indexOf('(', index)
            if (start < 0) {
                out.append(text, index, text.length)
                break
            }
            val end = matchingParenthesis(text, start)
            if (end < 0) {
                out.append(text, index, start + 1)
                index = start + 1
                continue
            }
            val candidate = text.substring(start, end + 1)
            if (!isSentinel(candidate) || source.contains(candidate)) {
                out.append(text, index, end + 1)
                index = end + 1
                continue
            }
            out.append(text, index, start)
            // Removing an inline sentinel must not leave a double space.
            index =
                if (out.isNotEmpty() && out.last() == ' ' && end + 1 < text.length && text[end + 1] == ' ') {
                    end + 2
                } else {
                    end + 1
                }
        }
        return out.toString()
    }

    private fun matchingParenthesis(
        text: String,
        start: Int,
    ): Int {
        var depth = 0
        for (position in start until text.length) {
            when (text[position]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return position
                }
            }
        }
        return -1
    }

    private fun isSentinel(candidate: String): Boolean {
        val lower = candidate.lowercase()
        if (lower in BARE_SENTINELS) return true
        val annotated = lower.startsWith("(note:") || lower.startsWith("(remarque:")
        return annotated && META_MARKERS.any(lower::contains)
    }

    private companion object {
        /** A marker emitted on its own, without the model's `Note:` wrapper. */
        val BARE_SENTINELS =
            setOf(
                "(no output)",
                "(no text to translate)",
                "(nothing to translate)",
            )

        /**
         * The model's own vocabulary when it refuses to translate a fragment:
         * an empty answer, a whitespace bookkeeping note, or a self-description
         * of the output it produced. A *genuine* editorial note (`(Note: verified
         * on JDK 25)`) carries none of them and is preserved.
         */
        val META_MARKERS =
            listOf(
                "no french text",
                "no source text",
                "nothing to translate",
                "no text to translate",
                "no output",
                "nothing because no source",
                "intentionally empty",
                "output is empty",
                "trailing space",
                "leading space",
                "output preserves",
                "output includes",
                "exact characters",
                "original spacing",
                "system requires at least one character",
                "provided no text",
                "provided no source",
                "as in the original",
                "as in the source",
                "as in the input",
                "matching the original",
                "matching the input",
                "the user provided no",
            )
    }
}
