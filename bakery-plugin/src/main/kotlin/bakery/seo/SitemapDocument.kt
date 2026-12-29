package bakery.seo

/**
 * CHE-BAKERY-EXTRACT US-4b — one language's `sitemap.xml` template, canonical and
 * complete.
 *
 * Two defects are prevented by construction:
 *   - the `<loc>` of a variant must carry that language's own `{lang}/` prefix,
 *     otherwise every translation is submitted as a duplicate of the reference;
 *   - the alternate block must declare the full language catalog, not only the
 *     reference and one translation.
 *
 * The document is a Thymeleaf template: it iterates the published content at bake
 * time. Site-agnostic: the host expression, the record variable, the collection
 * expression, the record filter, the last-modification expression, the language
 * list and the reference language are all caller data. Pure string builder: no
 * I/O, no Gradle, no Thymeleaf engine.
 */
public object SitemapDocument {
    /** The JBake host expression; the configured host must end with `/`. */
    public const val HOST_EXPRESSION: String = "\${config.site_host}"

    /** The default name bound by the `th:each` over the published content. */
    public const val RECORD_VARIABLE: String = "content"

    /** The default published-content collection expression. */
    public const val COLLECTION_EXPRESSION: String = "\${published_content}"

    private const val HEADER =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\" " +
            "xmlns:th=\"http://www.thymeleaf.org\" " +
            "xmlns:xhtml=\"http://www.w3.org/1999/xhtml\" " +
            "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " +
            "xsi:schemaLocation=\"http://www.sitemaps.org/schemas/sitemap/0.9 " +
            "http://www.sitemaps.org/schemas/sitemap/0.9/sitemap.xsd\">"

    /**
     * The `<loc>` `th:text` expression: the page URL with its own language prefix
     * (the reference at the root, every other under `{lang}/`).
     */
    public fun locExpression(
        language: String,
        defaultLanguage: String,
        hostExpression: String = HOST_EXPRESSION,
        pathExpression: String = "\${$RECORD_VARIABLE.uri}",
    ): String {
        require(language.isNotBlank()) { "language must not be blank" }
        require(defaultLanguage.isNotBlank()) { "defaultLanguage must not be blank" }
        return if (language == defaultLanguage) {
            "$hostExpression + $pathExpression"
        } else {
            "$hostExpression + '$language/' + $pathExpression"
        }
    }

    /**
     * The whole document for [language].
     *
     * @param recordFilterExpression optional `th:if` expression applied to each
     *   `<url>` (a site may need to exclude non-indexable mirrors)
     */
    public fun render(
        language: String,
        languages: List<String>,
        defaultLanguage: String,
        hostExpression: String = HOST_EXPRESSION,
        recordVariable: String = RECORD_VARIABLE,
        collectionExpression: String = COLLECTION_EXPRESSION,
        recordFilterExpression: String? = null,
        lastmodExpression: String = "\${#dates.format($recordVariable.date,\"yyyy-MM-dd\")}",
    ): String {
        require(language in languages) { "language '$language' is not in the catalog" }
        val pathExpression = "\${$recordVariable.uri}"
        val loc = locExpression(language, defaultLanguage, hostExpression, pathExpression)
        val alternates =
            HreflangAlternates.sitemapBlock(
                languages = languages,
                defaultLanguage = defaultLanguage,
                pathExpression = pathExpression,
                hostExpression = hostExpression,
            )
        val filter = recordFilterExpression?.let { " th:if=\"$it\"" } ?: ""
        return buildString {
            append(HEADER).append('\n')
            append("    <th:block th:each=\"$recordVariable: $collectionExpression\">\n")
            append("        <url$filter>\n")
            append("            <loc th:text=\"").append(loc).append("\">loc</loc>\n")
            append("            <lastmod th:text='").append(lastmodExpression).append("'>lastmod</lastmod>\n")
            append(alternates).append('\n')
            append("        </url>\n")
            append("    </th:block>\n")
            append("</urlset>\n")
        }
    }
}
