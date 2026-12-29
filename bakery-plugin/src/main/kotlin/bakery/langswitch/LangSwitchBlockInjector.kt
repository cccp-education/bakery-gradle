package bakery.langswitch

/**
 * CHE-BAKERY-EXTRACT US-5 — injects a rendered switcher block into `menu.thyme`
 * behind explicit comment markers.
 *
 * Unlike [LangSwitchInjector], which rewrites the *contents* of the historical
 * `lang-switcher-container`, this injector owns the **whole** container: the
 * rendered block (button + items) replaces everything between the markers. It is
 * idempotent by construction (Ink Economy Law): a second run replaces the marked
 * block instead of appending, so the delta store stays meaningful. A legacy block
 * (the historical `lang-switcher-container` `<div>`) is migrated once — rewritten
 * in place with the markers — then every later run is a stable replacement.
 *
 * The markers are data, not policy: a consumer passes its own pair (the site's
 * historical `che-i18n` pair, a new namespace, …) so moving this mechanic into
 * the shared plugin never rewrites an existing tree.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no network.
 */
public class LangSwitchBlockInjector(
    private val startMarker: String = DEFAULT_START_MARKER,
    private val endMarker: String = DEFAULT_END_MARKER,
) {
    init {
        require(startMarker.isNotBlank()) { "startMarker must not be blank" }
        require(endMarker.isNotBlank()) { "endMarker must not be blank" }
        require(startMarker != endMarker) { "startMarker and endMarker must differ" }
    }

    /**
     * The legacy container has no nested `<div>`, so the lazy match closes on
     * its own `</div>` — the exact block the theme shipped before the marker.
     */
    private val legacyBlock =
        Regex(
            """[ \t]*<div class="nav-item dropdown lang-switcher-container[^"]*">[\s\S]*?</div>""",
            RegexOption.MULTILINE,
        )

    private val markedBlock =
        Regex(
            Regex.escape(startMarker) + "[\\s\\S]*?" + Regex.escape(endMarker),
            RegexOption.MULTILINE,
        )

    public fun inject(
        menuThyme: String,
        renderedBlock: String,
    ): String {
        val marked = "$startMarker\n$renderedBlock\n$endMarker"

        markedBlock.find(menuThyme)?.let { match ->
            return menuThyme.replace(match.value, marked)
        }

        legacyBlock.find(menuThyme)?.let { match ->
            return menuThyme.replace(match.value, marked)
        }

        return menuThyme
    }

    public companion object {
        public const val DEFAULT_START_MARKER: String = "<!-- bakery:lang-switcher:start -->"
        public const val DEFAULT_END_MARKER: String = "<!-- bakery:lang-switcher:end -->"
    }
}
