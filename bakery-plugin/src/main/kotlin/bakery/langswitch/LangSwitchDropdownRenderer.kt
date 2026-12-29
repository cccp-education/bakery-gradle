package bakery.langswitch

/**
 * CHE-BAKERY-EXTRACT US-5 — renders the complete navigation language switcher.
 *
 * Produces the Bootstrap dropdown a theme expects (`lang-switcher-container`)
 * with one `data-lang` entry per offered language, the current one marked
 * `active`, each entry carrying its native label, flag and the native
 * `aria-label` of the button (WCAG 3.1.1: a visitor reading a `lang="zh"` page
 * never meets an English label).
 *
 * The `th:href` of every entry delegates to the single shared same-page rule
 * [LangSwitchPath.thymeleafHref] — the switcher preserves the page the visitor
 * stands on instead of dropping them on the language root.
 *
 * Pure function: the caller supplies the options and the current language; the
 * output is deterministic HTML. No I/O, no Gradle, no network.
 */
public class LangSwitchDropdownRenderer(
    private val options: List<LangSwitchOption>,
    private val defaultLanguage: String,
) {
    init {
        require(options.isNotEmpty()) { "options must not be empty" }
        require(options.any { it.code == defaultLanguage }) {
            "defaultLanguage '$defaultLanguage' is not among the options"
        }
    }

    public fun render(currentLanguage: String): String {
        val current =
            options.firstOrNull { it.code == currentLanguage }
                ?: error("currentLanguage '$currentLanguage' is not among the options")

        val header =
            """                <div class="nav-item dropdown lang-switcher-container ms-lg-2">
                    <button class="btn btn-outline-secondary dropdown-toggle lang-dropdown-btn"
                            type="button"
                            id="langDropdown"
                            data-bs-toggle="dropdown"
                            aria-expanded="false"
                            aria-label="${current.switcherLabel}">
                        <span class="me-1">${current.flag}</span>
                        <span class="ms-1">${current.code.uppercase()}</span>
                    </button>
                    <ul class="dropdown-menu dropdown-menu-end" aria-labelledby="langDropdown">"""

        val items = options.joinToString("\n") { option -> item(option, current.code) }

        return "$header\n$items\n                    </ul>\n                </div>"
    }

    private fun item(
        option: LangSwitchOption,
        currentLanguage: String,
    ): String {
        val href = LangSwitchPath.thymeleafHref(currentLanguage, option.code, defaultLanguage)
        val activeClass = if (option.code == currentLanguage) " active" else ""
        return """                        <li><a class="dropdown-item lang-option$activeClass" th:href="$href" data-lang="${option.code}">
                            <span class="lang-flag me-2" aria-hidden="true">${option.flag}</span>${option.nativeName}
                        </a></li>"""
    }
}
