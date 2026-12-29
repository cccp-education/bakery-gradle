package bakery.i18n.client

import bakery.i18n.js.I18nJsDictionary

/**
 * CHE-SITE-MODELS US-9e — the shared mechanics of a **client-side** i18n site
 * (the dictionary strategy: `i18n.js` + additive patches, `data-i18n` attributes).
 *
 * A client site renders one HTML tree and relocalises in place from a JS
 * dictionary: a key missing from a language silently falls back (`language → en →
 * fr → key`) or is displayed verbatim. The guards that prevent it all need the
 * same three primitives, extracted here so talaria.school and every other client
 * site cannot diverge:
 *
 *   - [attributeKeys] — the `data-i18n` / `data-i18n-ph` keys a baked page emits;
 *   - [keys] — the keys a dictionary source defines, per language (chrome
 *     dictionary and additive patch share the block grammar);
 *   - [floor] — the reference language's keys, excluding markup variants
 *     (`<key>.html` is locale-rich markup, never part of the required floor).
 *
 * Pure functions: strings in, values out. No I/O, no Gradle, no LLM.
 */
public object ClientDictionary {
    public const val HTML_VARIANT_SUFFIX: String = ".html"

    private val I18N_ATTRIBUTE = Regex("""data-i18n(?:-ph)?="([^"]*)"""")

    /** The i18n keys a baked page emits, deduplicated in document order. */
    public fun attributeKeys(html: String): List<String> =
        I18N_ATTRIBUTE
            .findAll(html)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

    /** The key set owned by each language of the given source(s), merged in order. */
    public fun keys(vararg sources: String): Map<String, Set<String>> =
        I18nJsDictionary
            .parse(*sources)
            .mapValues { (_, entries) -> entries.keys.toCollection(LinkedHashSet()) }

    /**
     * The keys of the [languages] that must exist for a page key to resolve,
     * merged (site guard `I18nKeyGuard` semantics: a baked key is defined when
     * *any* reference language owns it).
     */
    public fun referenceKeys(
        sources: List<String>,
        languages: List<String>,
    ): Set<String> {
        val dictionary = keys(*sources.toTypedArray())
        return languages.flatMap { dictionary[it].orEmpty() }.toSet()
    }

    /** The reference language's required floor, markup variants excluded. */
    public fun floor(
        sources: List<String>,
        referenceLanguage: String,
    ): List<String> =
        keys(*sources.toTypedArray())
            .get(referenceLanguage)
            .orEmpty()
            .filterNot { it.endsWith(HTML_VARIANT_SUFFIX) }
            .sorted()
}
