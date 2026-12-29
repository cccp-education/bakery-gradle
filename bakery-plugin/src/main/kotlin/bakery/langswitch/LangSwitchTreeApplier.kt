package bakery.langswitch

import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-5 — the result of one switcher pass over a site tree.
 *
 * [changed] and [unchanged] are tree-relative `menu.thyme` paths; [skipped] lists
 * the language codes whose menu was not updated: absent (partial corpus,
 * decision D8 — a language whose variant does not exist is never created, the CI
 * deploys what exists) or not offered (a menu that would expose a dead link is
 * never rewritten).
 */
public data class LangSwitchTreeReport(
    val changed: List<String>,
    val unchanged: List<String>,
    val skipped: List<String>,
) {
    /** Every tree-relative `menu.thyme` path that now carries the switcher block. */
    val injected: List<String> get() = changed + unchanged

    val isSuccess: Boolean get() = true
}

/**
 * CHE-BAKERY-EXTRACT US-5 — applies the language switcher to a whole site tree.
 *
 * The mechanics are generic; the *data* is not: the caller supplies the offered
 * options (native labels, flags, aria-labels) and the languages the menu may
 * offer. [offeredLanguages] is the reachability rule of the consumer — a variant
 * that does not exist or is not deployable must never be offered, because an
 * offered `data-lang` with no page is a 404 the visitor can click.
 *
 * Every language of [options] is visited so a skipped variant is *reported*;
 * only the [offeredLanguages] subset is rendered. The menu is resolved through
 * [LangSwitchMenuLayout], so both the materialised `i18n/{lang}/templates/`
 * layout and the direct `{lang}/templates/` layout are found.
 *
 * Ink Economy Law: a menu already carrying the block is left byte-identical, so
 * the pass is idempotent and the delta store stays meaningful.
 *
 * This is the DDD application layer: pure orchestration over the renderer and
 * the injector, with a thin filesystem boundary.
 */
public class LangSwitchTreeApplier(
    private val options: List<LangSwitchOption>,
    private val defaultLanguage: String,
    private val offeredLanguages: List<String> = options.map { it.code },
    private val injector: LangSwitchBlockInjector = LangSwitchBlockInjector(),
) {
    init {
        require(options.isNotEmpty()) { "options must not be empty" }
        require(options.any { it.code == defaultLanguage }) {
            "defaultLanguage '$defaultLanguage' is not among the options"
        }
        require(offeredLanguages.isNotEmpty()) { "offeredLanguages must not be empty" }
        val known = options.map { it.code }.toSet()
        require(offeredLanguages.all { it in known }) {
            "offeredLanguages must be a subset of the options: ${offeredLanguages - known}"
        }
    }

    public fun apply(siteRoot: File): LangSwitchTreeReport {
        val renderer =
            LangSwitchDropdownRenderer(options.filter { it.code in offeredLanguages }, defaultLanguage)

        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        options.forEach { option ->
            if (option.code !in offeredLanguages) {
                skipped += option.code
                return@forEach
            }

            val menu = LangSwitchMenuLayout.resolve(siteRoot, option.code, defaultLanguage)
            if (menu == null) {
                skipped += option.code
                return@forEach
            }

            val before = menu.readText()
            val after = injector.inject(before, renderer.render(option.code))
            val relative = menu.toRelativeString(siteRoot)
            if (after != before) {
                menu.writeText(after)
                changed += relative
            } else {
                unchanged += relative
            }
        }

        return LangSwitchTreeReport(changed = changed, unchanged = unchanged, skipped = skipped)
    }
}
