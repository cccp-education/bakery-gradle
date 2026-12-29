package bakery.site.appearance

import bakery.i18n.chrome.ChromeRewrite

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — adds a semantic title to a contact form.
 *
 * A contact form whose `<h2>` was commented out has no visible or semantic title.
 * A `<legend>` inside a `<fieldset>` keeps the title in the accessibility tree even
 * when JavaScript is disabled, and the fieldset groups the fields for assistive
 * technologies.
 *
 * The transform is *structure-anchored*: it targets the live
 * `<form id="contact-form">` and wraps everything between its opening and closing
 * tags. The success/error alert divs live outside the form and therefore stay
 * outside the fieldset.
 *
 * It is comment-aware ([ChromeRewrite.liveMask]): a commented-out twin of the form
 * is never targeted, and a commented `<legend>` never counts as an existing one.
 *
 * Ink Economy Law: a form already carrying a live `<legend>` is a strict no-op,
 * so a second pass is byte-identical.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object ContactFormLegend {
    public fun apply(
        template: String,
        title: String,
    ): ContactFormLegendResult {
        require(title.isNotBlank()) { "contact form legend title must not be blank" }
        if (template.isEmpty()) return ContactFormLegendResult(template, inserted = false)

        val live = ChromeRewrite.liveMask(template)
        val form =
            FORM_ANCHOR
                .findAll(template)
                .firstOrNull { live.getOrElse(it.range.first) { false } }
                ?: return ContactFormLegendResult(template, inserted = false)
        val openEnd = form.range.last + 1
        val closeStart =
            findLiveClose(template, live, openEnd)
                ?: return ContactFormLegendResult(template, inserted = false)

        if (hasLiveLegend(template, live, openEnd, closeStart)) {
            return ContactFormLegendResult(template, inserted = false)
        }

        val newline = if (template.contains("\r\n")) "\r\n" else "\n"
        val lineStart = template.lastIndexOf('\n', form.range.first).let { if (it < 0) 0 else it + 1 }
        val indent = template.substring(lineStart, form.range.first).takeWhile { it == ' ' || it == '\t' }
        val unit = if (indent.startsWith("\t")) "\t" else "    "
        val childIndent = indent + unit

        val body = template.substring(openEnd, closeStart).trimEnd()
        val reindented =
            body
                .lines()
                .joinToString(newline) { line -> if (line.isEmpty()) line else unit + line }
                .removePrefix(newline)

        val output =
            buildString {
                append(template, 0, openEnd)
                append(newline)
                append(childIndent).append("<fieldset>").append(newline)
                append(childIndent).append(unit)
                append("<legend class=\"contact-form-legend\">")
                append(escapeText(title))
                append("</legend>")
                if (reindented.isNotEmpty()) {
                    append(newline)
                    append(reindented)
                }
                append(newline)
                append(childIndent).append("</fieldset>")
                append(newline).append(indent)
                append(template, closeStart, template.length)
            }

        return ContactFormLegendResult(output, inserted = true)
    }

    private fun findLiveClose(
        template: String,
        live: BooleanArray,
        from: Int,
    ): Int? {
        var cursor = template.indexOf(CLOSE_TAG, from)
        while (cursor >= 0) {
            if (live.getOrElse(cursor) { false }) return cursor
            cursor = template.indexOf(CLOSE_TAG, cursor + CLOSE_TAG.length)
        }
        return null
    }

    private fun hasLiveLegend(
        template: String,
        live: BooleanArray,
        from: Int,
        to: Int,
    ): Boolean {
        val lower = template.lowercase()
        var cursor = lower.indexOf(LEGEND_OPEN, from)
        while (cursor in from until to) {
            if (live.getOrElse(cursor) { false }) return true
            cursor = lower.indexOf(LEGEND_OPEN, cursor + LEGEND_OPEN.length)
        }
        return false
    }

    private fun escapeText(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    /**
     * The contact form of the contact section. The `id` is the structural anchor;
     * never the surrounding prose.
     */
    public val FORM_ANCHOR: Regex =
        Regex("""<form\b[^>]*\bid\s*=\s*["']contact-form["'][^>]*>""")

    private const val CLOSE_TAG = "</form>"
    private const val LEGEND_OPEN = "<legend"
}

/**
 * The result of one legend pass. [inserted] is false when the form is already
 * titled (Ink Economy Law: a converged form is a byte-identical no-op) or when no
 * live form was found.
 */
public data class ContactFormLegendResult(
    val output: String,
    val inserted: Boolean,
)
