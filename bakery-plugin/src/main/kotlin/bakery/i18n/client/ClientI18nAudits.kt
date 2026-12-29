package bakery.i18n.client

/**
 * CHE-SITE-MODELS US-9e — one baked page emitting an i18n key absent from every
 * reference language (the client dictionary would display the key verbatim).
 */
public data class UndefinedClientKey(
    val page: String,
    val key: String,
)

/**
 * CHE-SITE-MODELS US-9e — one language missing a key of the reference floor
 * (the client fallback chain would silently render another language).
 */
public data class MissingClientTranslation(
    val language: String,
    val key: String,
)

/** One template whose required i18n key is unwired or undefined. */
public data class MissingTemplateKey(
    val template: String,
    val key: String,
)

/**
 * CHE-SITE-MODELS US-9e — the three client-side i18n guards, over text only.
 *
 * The site owns the file reads (output dir, dictionary files, templates) and the
 * page/template lists (data); the borough owns the rules, so talaria.school and a
 * future client site cannot diverge on what "defined" or "wired" means.
 *
 * Pure functions: maps of text in, violations out. No I/O, no Gradle, no LLM.
 */
public object I18nKeyAudit {
    /**
     * A baked key must exist in at least one reference language: the client
     * dictionary falls back to the key itself otherwise, displaying it verbatim.
     */
    public fun audit(
        pages: Map<String, String>,
        dictionarySources: List<String>,
        languages: List<String>,
    ): List<UndefinedClientKey> {
        val defined = ClientDictionary.referenceKeys(dictionarySources, languages)
        return pages.entries.flatMap { (page, html) ->
            ClientDictionary
                .attributeKeys(html)
                .filterNot { it in defined }
                .map { UndefinedClientKey(page, it) }
        }
    }
}

public object I18nCoverageAudit {
    /**
     * Every supported language must own the reference language's floor: the
     * fallback chain (`language → en → fr → key`) otherwise hides a whole
     * untranslated language behind English.
     */
    public fun audit(
        dictionarySources: List<String>,
        supportedLanguages: List<String>,
        referenceLanguage: String,
    ): List<MissingClientTranslation> =
        audit(
            ClientDictionary.keys(*dictionarySources.toTypedArray()),
            supportedLanguages,
            referenceLanguage,
        )

    /** The same rule over an already-parsed dictionary (a caller may merge sources). */
    public fun audit(
        dictionary: Map<String, Set<String>>,
        supportedLanguages: List<String>,
        referenceLanguage: String,
    ): List<MissingClientTranslation> {
        val floor =
            dictionary[referenceLanguage]
                .orEmpty()
                .filterNot { it.endsWith(ClientDictionary.HTML_VARIANT_SUFFIX) }
                .sorted()
        return supportedLanguages
            .filter { it != referenceLanguage }
            .flatMap { language ->
                val owned = dictionary[language].orEmpty()
                floor.filterNot { it in owned }.map { MissingClientTranslation(language, it) }
            }
    }
}

public object TemplateI18nAudit {
    private val I18N_ATTRIBUTES = listOf("data-i18n", "data-i18n-ph")

    /**
     * Each required key must be **wired** in the template source (a `data-i18n`
     * attribute) **and** defined in the dictionary — a wired key that resolves
     * nowhere is the same silent gap as a bare literal.
     */
    public fun audit(
        templates: Map<String, String>,
        contracts: Map<String, List<String>>,
        dictionarySources: List<String>,
        languages: List<String>,
    ): List<MissingTemplateKey> {
        val defined = ClientDictionary.referenceKeys(dictionarySources, languages)
        return contracts.entries
            .sortedBy { it.key }
            .flatMap { (template, keys) ->
                val source = templates[template].orEmpty()
                keys
                    .sorted()
                    .filterNot { key -> isWired(source, key) && key in defined }
                    .map { key -> MissingTemplateKey(template, key) }
            }
    }

    private fun isWired(
        source: String,
        key: String,
    ): Boolean = I18N_ATTRIBUTES.any { attribute -> source.contains("""$attribute="$key"""") }
}
