package bakery.i18n.model

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/**
 * CHE-SITE-MODELS US-9b — the `i18n:` block of `site.yml`.
 *
 * Every field is optional: a site that declares nothing keeps its current
 * behaviour (`mode = auto`, layout-detected). [languages] empty means "the site
 * does not restrict the languages"; a consumer falls back to the N0 catalogue.
 * [dictionaries] empty means "detect the client dictionaries by convention"
 * (see [SiteModelResolver.defaultDictionaryCandidates]).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class I18nSettings(
    val mode: I18nMode = I18nMode.AUTO,
    val sourceLanguage: String = "fr",
    val languages: List<String> = emptyList(),
    val dictionaries: List<String> = emptyList(),
)
