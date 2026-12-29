package bakery.seo

/**
 * CHE-ADOPT-1 — the read-only audit of a **localised SEO head**.
 *
 * `LocalizedSeoHead` repairs the locale-blind fields of a variant head; this
 * audit proves the repair held: a variant declares its own `og:locale` and its
 * `canonical`/`og:url` carry the `{lang}/` prefix (the reference stays
 * prefixless). Extracted from cheroliv.com so the guard and the repair share one
 * definition.
 */
public object SeoHeadLocaleAudit {
    public enum class Defect(
        public val kind: String,
    ) {
        CANONICAL_NOT_LOCALIZED("canonical-not-localized"),
        OG_URL_NOT_LOCALIZED("og-url-not-localized"),
        OG_LOCALE_MISMATCH("og-locale-mismatch"),
    }

    public fun audit(
        header: String,
        language: String,
        defaultLanguage: String,
    ): Set<Defect> {
        val defects = linkedSetOf<Defect>()
        val languagePrefix = canonicalPrefix(language, defaultLanguage)

        canonicalExpression(header)?.let { expression ->
            if (!isLocalised(expression, languagePrefix)) defects += Defect.CANONICAL_NOT_LOCALIZED
        }
        ogUrlExpression(header)?.let { expression ->
            if (!isLocalised(expression, languagePrefix)) defects += Defect.OG_URL_NOT_LOCALIZED
        }
        ogLocale(header)?.let { value ->
            if (!declaresOwnLanguage(value, language)) defects += Defect.OG_LOCALE_MISMATCH
        }
        return defects
    }

    public fun canonicalPrefix(
        language: String,
        defaultLanguage: String,
    ): String {
        require(language.isNotBlank()) { "language must not be blank" }
        require(defaultLanguage.isNotBlank()) { "defaultLanguage must not be blank" }
        return if (language == defaultLanguage) "" else "$language/"
    }

    public fun languageOf(locale: String): String? = locale.substringBefore('_').substringBefore('-').takeIf { it.isNotBlank() }

    private fun declaresOwnLanguage(
        value: String,
        language: String,
    ): Boolean = languageOf(value)?.equals(language, ignoreCase = true) == true

    private fun isLocalised(
        expression: String,
        languagePrefix: String,
    ): Boolean {
        val prefixedWithOwn = languagePrefix.isNotEmpty() && expression.contains("+ '$languagePrefix'")
        val prefixedWithReference = languagePrefix.isEmpty() && Regex("""\+\s*'[a-z]{2}/'""").containsMatchIn(expression)
        return if (languagePrefix.isEmpty()) !prefixedWithReference else prefixedWithOwn
    }

    private fun canonicalExpression(header: String): String? = tagExpression(header, "rel=\"canonical\"")

    private fun ogUrlExpression(header: String): String? = tagExpression(header, "property=\"og:url\"")

    private fun tagExpression(
        header: String,
        marker: String,
    ): String? =
        header
            .lineSequence()
            .firstOrNull { it.contains(marker) }
            ?.let { EXPRESSION.find(it)?.groupValues?.get(1) }

    private fun ogLocale(header: String): String? =
        header
            .lineSequence()
            .firstOrNull { it.contains("property=\"og:locale\"") }
            ?.let { OG_LOCALE.find(it)?.groupValues?.get(1) }

    private val EXPRESSION = Regex("""th:(?:href|content)="([^"]*)"""")
    private val OG_LOCALE = Regex("""content="([^"]*)"""")
}
