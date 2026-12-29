package bakery.i18n.model

/**
 * CHE-SITE-MODELS US-9b — the structural layout a site uses, detected from the
 * filesystem (never guessed from the mode).
 *
 * [VARIANTS] is `{bake}/i18n/` carrying at least one language directory,
 * [SINGLE_TREE] is a bake tree with client dictionaries and no variants, and
 * [NONE] is a monolingual tree (no variant, no dictionary).
 */
public enum class SiteLayout {
    VARIANTS,
    SINGLE_TREE,
    NONE,
}

/**
 * CHE-SITE-MODELS US-9b — the resolved i18n model of one site: the declared (or
 * auto-detected) [mode], the [layout] it must be consistent with, the language
 * set and the client dictionaries (empty outside [I18nMode.CLIENT]).
 *
 * A consumer (task, guard, scaffold) reads this descriptor instead of
 * re-interpreting `site.yml` or re-walking the tree.
 */
public data class SiteModel(
    val mode: I18nMode,
    val layout: SiteLayout,
    val sourceLanguage: String,
    val languages: List<String>,
    val dictionaries: List<String> = emptyList(),
) {
    val isMultilingual: Boolean get() = mode == I18nMode.BAKED || mode == I18nMode.CLIENT
}
