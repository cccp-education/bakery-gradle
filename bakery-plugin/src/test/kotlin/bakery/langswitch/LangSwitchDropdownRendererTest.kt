package bakery.langswitch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-BAKERY-EXTRACT US-5 — the switcher renders one entry per offered option,
 * marks the current language, keeps the theme's structural markers and carries
 * the page-aware `th:href` of the single shared rule.
 */
class LangSwitchDropdownRendererTest {
    private val options =
        listOf(
            LangSwitchOption("fr", "Français", "🇫🇷"),
            LangSwitchOption("en", "English", "🇬🇧"),
            LangSwitchOption("ar", "العربية", "🇸🇦"),
        )

    @Test
    fun `offers one entry per option`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("fr")

        assertThat(Regex("""data-lang="([a-z]{2})"""").findAll(html).map { it.groupValues[1] }.toList())
            .containsExactly("fr", "en", "ar")
    }

    @Test
    fun `marks the current language active and keeps the page on every link`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("ar")

        assertThat(html)
            .contains("""lang-option active" th:href="${LangSwitchPath.thymeleafHref("ar", "ar", "fr")}" data-lang="ar"""")
        assertThat(html)
            .contains("""class="dropdown-item lang-option" th:href="${LangSwitchPath.thymeleafHref("ar", "en", "fr")}" data-lang="en"""")
    }

    @Test
    fun `keeps the theme structural markers`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("fr")

        assertThat(html).contains("lang-switcher-container")
        assertThat(html).contains("lang-dropdown-btn")
        assertThat(html).contains("""aria-labelledby="langDropdown"""")
    }

    @Test
    fun `shows the current language in the button`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("ar")

        assertThat(html).contains("<span class=\"me-1\">🇸🇦</span>")
        assertThat(html).contains("<span class=\"ms-1\">AR</span>")
    }

    @Test
    fun `renders the native name, never the raw code`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("fr")

        assertThat(html).contains("العربية")
        assertThat(html).contains("English")
    }

    @Test
    fun `every entry renders its country flag glyph`() {
        val html = LangSwitchDropdownRenderer(options, "fr").render("fr")

        options.forEach { option ->
            assertThat(html)
                .withFailMessage("The '${option.code}' entry must carry its country flag ${option.flag}")
                .contains(option.flag)
        }
    }

    @Test
    fun `rejects a current language that is not offered`() {
        assertThat(
            runCatching { LangSwitchDropdownRenderer(options, "fr").render("de") }.exceptionOrNull(),
        ).isInstanceOf(IllegalStateException::class.java)
    }

    @Test
    fun `rejects an empty option list`() {
        assertThat(
            runCatching { LangSwitchDropdownRenderer(emptyList(), "fr") }.exceptionOrNull(),
        ).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects a default language that is not offered`() {
        assertThat(
            runCatching { LangSwitchDropdownRenderer(options, "de") }.exceptionOrNull(),
        ).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `the button aria-label is translated, never hardcoded English`() {
        val optionsWithLabel =
            listOf(
                LangSwitchOption("fr", "Français", "🇫🇷", switcherLabel = "Sélectionner la langue"),
                LangSwitchOption("en", "English", "🇬🇧", switcherLabel = "Select language"),
                LangSwitchOption("ar", "العربية", "🇸🇦", switcherLabel = "اختر اللغة"),
            )

        val ar = LangSwitchDropdownRenderer(optionsWithLabel, "fr").render("ar")
        val en = LangSwitchDropdownRenderer(optionsWithLabel, "fr").render("en")

        assertThat(ar).contains("""aria-label="اختر اللغة"""")
        assertThat(en).contains("""aria-label="Select language"""")
        assertThat(ar).doesNotContain("Select language")
    }
}
