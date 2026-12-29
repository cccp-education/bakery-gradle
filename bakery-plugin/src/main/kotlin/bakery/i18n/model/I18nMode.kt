package bakery.i18n.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * CHE-SITE-MODELS US-9b — the i18n strategy a site declares.
 *
 * Two real sites prove that "i18n" is not one problem:
 *
 *  - [BAKED] — one tree per language under `{bake}/i18n/{lang}/`, baked per
 *    language (hreflang, per-language Pagefind, block work state). cheroliv.com.
 *  - [CLIENT] — a single tree plus JS dictionaries switched at runtime, with key
 *    coverage and publication parity. talaria.school.
 *  - [NONE] — a monolingual site.
 *  - [AUTO] — the default: the layout decides (see [SiteModelResolver]).
 *
 * This enum is **vocabulary only** (no task, no pipeline): US-9b declares the
 * model, US-9c→9g extract the mechanics behind each mode.
 */
public enum class I18nMode(
    @get:JsonValue public val wire: String,
) {
    AUTO("auto"),
    BAKED("baked"),
    CLIENT("client"),
    NONE("none"),
    ;

    public companion object {
        @JsonCreator
        @JvmStatic
        public fun from(value: String): I18nMode {
            val normalised = value.trim().lowercase()
            return entries.firstOrNull { it.wire == normalised }
                ?: throw IllegalArgumentException(
                    "Unknown i18n.mode '$value' (expected ${entries.joinToString("|") { it.wire }})",
                )
        }
    }
}
