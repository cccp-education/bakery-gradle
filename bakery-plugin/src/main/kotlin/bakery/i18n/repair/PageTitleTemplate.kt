package bakery.i18n.repair

/**
 * CHE-VARIANT-PAGE-GUARD — the localized `<h1>` of a variant page template.
 *
 * A variant page (`content/blog.adoc`, `content/about.adoc`…) must keep a
 * non-blank AsciiDoc title, otherwise JBake silently drops it from the bake
 * (`{lang}/blog.html` never produced). The title is not editorial content: it is
 * the already-validated chrome label of the page template (`templates/blog.thyme`
 * `<h1>`), so it is read, never generated (Ink Economy Law: zero metered call).
 *
 * Pure function: HTML in, text out. No I/O, no Gradle, no LLM.
 */
public object PageTitleTemplate {
    private val H1 = Regex("(?is)<h1\\b[^>]*>(.*?)</h1>")
    private val TAG = Regex("(?s)<[^>]+>")
    private val WHITESPACE = Regex("\\s+")

    /** The plain-text `<h1>` of [html], or `null` when absent/blank. */
    public fun extract(html: String): String? =
        H1
            .find(html)
            ?.groupValues
            ?.get(1)
            ?.replace(TAG, "")
            ?.replace(WHITESPACE, " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
}
