package bakery.i18n.chrome

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-MODELS US-9d-2 — the chrome slot table is data: `name<TAB>anchor`
 * lines, comments and blanks ignored, malformed rows rejected.
 */
class ChromeSlotCatalogTest {
    @Test
    fun `parses name and anchor pairs`() {
        val slots =
            ChromeSlotCatalog.parse(
                """
                # name	anchor
                home	class="nav-link"[^>]*?'#home'[^>]*?>([^<]+)</a>
                themeDark	data-theme="dark"[\s\S]{0,200}?<i class="bi bi-moon me-2"></i>([^<\n]+?)\s*</button>
                """.trimIndent(),
            )

        assertThat(slots.map { it.first }).containsExactly("home", "themeDark")
        assertThat(slots.first().second.find("""class="nav-link" th:href="'#home'">Accueil</a>"""))
            .isNotNull
    }

    @Test
    fun `ignores blank lines and comments`() {
        val slots = ChromeSlotCatalog.parse("\n# a comment\n\nslot\tanchor([^\"]+)\n")

        assertThat(slots).hasSize(1)
        assertThat(slots.single().first).isEqualTo("slot")
    }

    @Test
    fun `rejects a row without a tab`() {
        assertThatThrownBy { ChromeSlotCatalog.parse("slot anchor") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("expected 'name<TAB>anchor'")
    }

    @Test
    fun `rejects a duplicate slot`() {
        assertThatThrownBy { ChromeSlotCatalog.parse("slot\ta([^<]+)\nslot\tb([^<]+)\n") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("duplicate slot 'slot'")
    }

    @Test
    fun `rejects an invalid anchor`() {
        assertThatThrownBy { ChromeSlotCatalog.parse("slot\t([^<]+\n") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("invalid anchor for 'slot'")
    }

    @Test
    fun `rejects an empty table`() {
        assertThatThrownBy { ChromeSlotCatalog.parse("# only a comment\n") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("no slot declared")
    }
}
