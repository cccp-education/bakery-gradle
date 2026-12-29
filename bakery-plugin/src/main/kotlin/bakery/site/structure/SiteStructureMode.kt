package bakery.site.structure

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * BKY-SITE-STRUCTURES SS-1 — the stable slug of a site structure mode.
 *
 * A mode is a **structure contract** shipped by bakery (`site-<mode>/`), never a
 * site instance. The wire values are kebab-case and part of the public model
 * (`site.model.yml`), so they are parsed strictly: an unknown mode is a
 * configuration error, never a silent fallback.
 */
public enum class SiteStructureMode(
    @get:JsonValue public val wire: String,
) {
    BASIC("basic"),
    BLOG("blog"),
    PERSONAL_BRAND("personal-brand"),
    POS("pos"),
    SOFTWARE_LIB("software-lib"),
    ;

    public companion object {
        @JsonCreator
        @JvmStatic
        public fun from(value: String): SiteStructureMode {
            val normalised = value.trim().lowercase()
            return entries.firstOrNull { it.wire == normalised }
                ?: throw IllegalArgumentException(
                    "Unknown site structure mode '$value' " +
                        "(expected ${entries.joinToString("|") { it.wire }})",
                )
        }
    }
}
