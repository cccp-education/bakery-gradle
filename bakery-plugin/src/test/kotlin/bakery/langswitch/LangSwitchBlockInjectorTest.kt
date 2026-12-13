package bakery.langswitch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-BAKERY-EXTRACT US-5 — injection must be idempotent.
 *
 * A re-run on an already-migrated menu is a strict no-op (Ink Economy Law): the
 * delta store makes the batch restartable, and the switcher must never grow a
 * second copy on each translation pass. The markers are data, so a consumer keeps
 * its historical namespace without a rewrite.
 */
class LangSwitchBlockInjectorTest {
    private val block =
        LangSwitchDropdownRenderer(
            listOf(LangSwitchOption("fr", "Français", "🇫🇷"), LangSwitchOption("en", "English", "🇬🇧")),
            "fr",
        ).render("fr")

    private fun injector() = LangSwitchBlockInjector("<!-- test:start -->", "<!-- test:end -->")

    @Test
    fun `migrates the legacy block in place`() {
        val menu =
            """
            <ul>
                <li>Blog</li>
            </ul>
            <div class="nav-item dropdown lang-switcher-container ms-lg-2">
                <button id="langDropdown">FR</button>
                <ul class="dropdown-menu"><li>French</li></ul>
            </div>
            """.trimIndent()

        val migrated = injector().inject(menu, block)

        assertThat(migrated).contains("<!-- test:start -->")
        assertThat(migrated).contains("<!-- test:end -->")
        assertThat(migrated).doesNotContain("<button id=\"langDropdown\">FR</button>")
        assertThat(migrated).contains("<li>Blog</li>")
    }

    @Test
    fun `re-running is a strict no-op`() {
        val menu =
            """
            <ul><li>Blog</li></ul>
            <div class="nav-item dropdown lang-switcher-container ms-lg-2">
                <ul><li>French</li></ul>
            </div>
            """.trimIndent()

        val once = injector().inject(menu, block)
        val twice = injector().inject(once, block)

        assertThat(twice).isEqualTo(once)
    }

    @Test
    fun `a menu without a switcher is returned untouched`() {
        val menu = "<ul><li>Blog</li></ul>"

        assertThat(injector().inject(menu, block)).isEqualTo(menu)
    }

    @Test
    fun `the migrated block carries every data-lang of the rendered switcher`() {
        val menu = """<div class="nav-item dropdown lang-switcher-container ms-lg-2"><ul></ul></div>"""

        val migrated = injector().inject(menu, block)

        assertThat(Regex("""data-lang="([a-z]{2})"""").findAll(migrated).map { it.groupValues[1] }.toList())
            .containsExactly("fr", "en")
    }

    @Test
    fun `the default markers are the generic bakery namespace`() {
        val migrated = LangSwitchBlockInjector().inject("""<div class="nav-item dropdown lang-switcher-container ms-lg-2"><ul></ul></div>""", block)

        assertThat(migrated).contains(LangSwitchBlockInjector.DEFAULT_START_MARKER)
        assertThat(migrated).contains(LangSwitchBlockInjector.DEFAULT_END_MARKER)
        assertThat(migrated).doesNotContain("che-i18n")
    }

    @Test
    fun `a historical namespace is preserved when supplied`() {
        val injector = LangSwitchBlockInjector("<!-- che-i18n:lang-switcher:start -->", "<!-- che-i18n:lang-switcher:end -->")

        val migrated = injector.inject("""<div class="nav-item dropdown lang-switcher-container ms-lg-2"><ul></ul></div>""", block)

        assertThat(migrated).contains("<!-- che-i18n:lang-switcher:start -->")
        assertThat(migrated).doesNotContain(LangSwitchBlockInjector.DEFAULT_START_MARKER)
    }
}
