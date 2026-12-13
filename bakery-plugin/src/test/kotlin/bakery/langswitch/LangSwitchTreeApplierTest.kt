package bakery.langswitch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-5 — the applier rewrites the reference menu and every
 * existing variant menu. A language whose variant does not exist is skipped: the
 * CI deploys a partial corpus, so the delta must stay deployable (decision D8).
 */
class LangSwitchTreeApplierTest {
    private val options =
        listOf(
            LangSwitchOption("fr", "Français", "🇫🇷"),
            LangSwitchOption("en", "English", "🇬🇧"),
            LangSwitchOption("ar", "العربية", "🇸🇦"),
        )

    private val applier = LangSwitchTreeApplier(options, "fr")

    @Test
    fun `injects into the reference and the existing variants`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/en")
        createMenu(root, "jbake/i18n/ar")

        val report = applier.apply(root.resolve("jbake"))

        assertThat(report.injected)
            .containsExactlyInAnyOrder("templates/menu.thyme", "i18n/en/templates/menu.thyme", "i18n/ar/templates/menu.thyme")
        assertThat(menu(root, "jbake")).contains("""data-lang="en"""")
        assertThat(menu(root, "jbake/i18n/ar")).contains("""data-lang="en"""")
    }

    @Test
    fun `skips a language whose variant directory is absent`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/en")

        val report = applier.apply(root.resolve("jbake"))

        assertThat(report.injected)
            .containsExactlyInAnyOrder("templates/menu.thyme", "i18n/en/templates/menu.thyme")
        assertThat(report.skipped).contains("ar")
    }

    @Test
    fun `a second run is a strict no-op`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/en")

        applier.apply(root.resolve("jbake"))
        val first = menu(root, "jbake")
        val report = applier.apply(root.resolve("jbake"))

        assertThat(menu(root, "jbake")).isEqualTo(first)
        assertThat(report.changed).isEmpty()
    }

    @Test
    fun `reports every menu the applier changed`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/en")

        val report = applier.apply(root.resolve("jbake"))

        assertThat(report.changed)
            .containsExactlyInAnyOrder("templates/menu.thyme", "i18n/en/templates/menu.thyme")
    }

    @Test
    fun `the current language of each variant marks itself active and keeps the page`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/ar")

        applier.apply(root.resolve("jbake"))

        assertThat(menu(root, "jbake/i18n/ar"))
            .contains("""lang-option active" th:href="${LangSwitchPath.thymeleafHref("ar", "ar", "fr")}" data-lang="ar"""")
    }

    @Test
    fun `resolves the direct variant layout as well as the materialised i18n layout`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/en")

        val report = applier.apply(root.resolve("jbake"))

        assertThat(report.injected).contains("en/templates/menu.thyme")
        assertThat(menu(root, "jbake/en")).contains("""data-lang="fr"""")
    }

    @Test
    fun `never offers a language outside the offered set`(
        @TempDir root: File,
    ) {
        createMenu(root, "jbake")
        createMenu(root, "jbake/i18n/en")
        createMenu(root, "jbake/i18n/ar")
        val offeredOnly = LangSwitchTreeApplier(options, "fr", offeredLanguages = listOf("fr", "en"))

        val report = offeredOnly.apply(root.resolve("jbake"))

        assertThat(report.skipped).contains("ar")
        assertThat(menu(root, "jbake")).doesNotContain("""data-lang="ar"""")
        assertThat(menu(root, "jbake/i18n/en")).doesNotContain("""data-lang="ar"""")
        assertThat(menu(root, "jbake/i18n/ar")).doesNotContain("lang-option")
    }

    private fun createMenu(
        root: File,
        relative: String,
    ) {
        val templates = root.resolve(relative).resolve("templates")
        templates.mkdirs()
        root.resolve(relative).resolve("content").mkdirs()
        templates.resolve("menu.thyme").writeText(
            """
            <nav>Blog</nav>
            <div class="nav-item dropdown lang-switcher-container ms-lg-2">
                <ul><li>French</li></ul>
            </div>
            """.trimIndent(),
        )
    }

    private fun menu(
        root: File,
        relative: String,
    ): String = root.resolve(relative).resolve("templates/menu.thyme").readText()
}
