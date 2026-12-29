package bakery.seo

/**
 * CHE-BAKERY-EXTRACT US-4b — the `hreflang` alternate block for a Thymeleaf
 * template (bake reference and per-language variant).
 *
 * `hreflang` is the only mechanism a crawler uses to learn that `/de/blog/x.html`
 * is the German translation of `/blog/x.html`. A site that declares only the
 * reference language and one translation leaves the rest invisible: the switcher
 * offers them and the sitemaps list them, but no `<link rel="alternate">` says
 * so.
 *
 * Two hosts render the same rule:
 *   - the HTML `<head>` — a self-contained `th:block` that derives the page path
 *     from the current content, so a single expression renders every alternate;
 *   - the sitemap URL entry — the same expression applied to the content path.
 *
 * Site-agnostic: the host expression, the path expression, the language list and
 * the reference language are caller data. Pure string builder: no I/O, no Gradle,
 * no Thymeleaf engine.
 */
public object HreflangAlternates {
    /** The JBake host expression; the configured host must end with `/`. */
    public const val HOST_EXPRESSION: String = "\${config.site_host}"

    /** The page path of the reference bake, relative to the site root. */
    public const val PAGE_EXPRESSION: String = "\${content.uri}"

    /**
     * The `th:href` expression for the alternate of [language] at [pathExpression].
     *
     * The reference resolves to `host + path`; every other language to
     * `host + '{lang}/' + path`.
     */
    public fun hrefExpression(
        language: String,
        pathExpression: String,
        defaultLanguage: String,
        hostExpression: String = HOST_EXPRESSION,
    ): String {
        require(language.isNotBlank()) { "language must not be blank" }
        require(pathExpression.isNotBlank()) { "pathExpression must not be blank" }
        require(defaultLanguage.isNotBlank()) { "defaultLanguage must not be blank" }
        val prefix = if (language == defaultLanguage) "" else "$language/"
        return if (prefix.isEmpty()) {
            "$hostExpression + $pathExpression"
        } else {
            "$hostExpression + '$prefix' + $pathExpression"
        }
    }

    /**
     * The self-contained HTML `<head>` block: it defines `hreflangPage` from
     * `content.uri` and emits one alternate link per language plus `x-default`.
     *
     * @param alternateGuardExpression optional `th:unless` expression applied to
     *   every non-reference alternate (for a site that must not advertise a
     *   `noindex` mirror as a translation)
     */
    public fun headerBlock(
        languages: List<String>,
        defaultLanguage: String,
        alternateGuardExpression: String? = null,
        indent: String = "        ",
    ): String =
        buildString {
            val link = "$indent    "
            append("$indent<th:block th:with=\"hreflangPage=(\${content.uri != null} ? \${content.uri} : '')\">\n")
            append(
                links(
                    tag = "link",
                    pathExpression = "\${hreflangPage}",
                    languages = languages,
                    defaultLanguage = defaultLanguage,
                    indent = link,
                    guardExpression = alternateGuardExpression,
                ),
            )
            append("\n$indent</th:block>")
        }

    /**
     * The sitemap `<xhtml:link>` alternates for every language, the reference
     * first and `x-default` last. The enclosing `<url>` is expected to be filtered
     * by the caller (no alternate guard is emitted).
     */
    public fun sitemapBlock(
        languages: List<String>,
        defaultLanguage: String,
        pathExpression: String = PAGE_EXPRESSION,
        hostExpression: String = HOST_EXPRESSION,
        indent: String = "            ",
    ): String =
        links(
            tag = "xhtml:link",
            pathExpression = pathExpression,
            languages = languages,
            defaultLanguage = defaultLanguage,
            indent = indent,
            guardExpression = null,
            hostExpression = hostExpression,
        )

    private fun links(
        tag: String,
        pathExpression: String,
        languages: List<String>,
        defaultLanguage: String,
        indent: String,
        guardExpression: String?,
        hostExpression: String = HOST_EXPRESSION,
    ): String =
        buildString {
            ordered(languages, defaultLanguage).forEach { language ->
                val unless =
                    if (guardExpression != null && language != defaultLanguage) {
                        " th:unless=\"$guardExpression\""
                    } else {
                        ""
                    }
                append(indent)
                append("<$tag rel=\"alternate\" hreflang=\"$language\"$unless th:href=\"")
                append(hrefExpression(language, pathExpression, defaultLanguage, hostExpression))
                append("\"/>\n")
            }
            append(indent)
            append("<$tag rel=\"alternate\" hreflang=\"x-default\" th:href=\"")
            append(hrefExpression(defaultLanguage, pathExpression, defaultLanguage, hostExpression))
            append("\"/>")
        }

    /** The reference first, then the remaining languages in the catalog order. */
    private fun ordered(
        languages: List<String>,
        defaultLanguage: String,
    ): List<String> = listOf(defaultLanguage) + languages.filter { it != defaultLanguage }
}
