package bakery.seo

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class HreflangAlternatesTest {
    private val languages = listOf("fr", "en", "de", "fa")
    private val defaultLanguage = "fr"

    private fun alternateLines(block: String): List<String> = block.split("\n").filter { it.contains("hreflang=") }

    @Test
    fun `declares every language plus x-default`() {
        val lines = alternateLines(HreflangAlternates.headerBlock(languages, defaultLanguage))

        languages.forEach { language ->
            assertThat(lines).anyMatch { it.contains("hreflang=\"$language\"") }
        }
        assertThat(lines).anyMatch { it.contains("hreflang=\"x-default\"") }
        assertThat(lines).hasSize(languages.size + 1)
    }

    @Test
    fun `the header block is self-contained with its own page path`() {
        val block = HreflangAlternates.headerBlock(languages, defaultLanguage)

        assertThat(block).contains("th:with=\"hreflangPage=")
        assertThat(block).contains("<th:block").contains("</th:block>")
    }

    @Test
    fun `the reference is declared first and x-default last`() {
        val lines = alternateLines(HreflangAlternates.headerBlock(languages, defaultLanguage))

        assertThat(lines.first()).contains("hreflang=\"$defaultLanguage\"")
        assertThat(lines.last()).contains("hreflang=\"x-default\"")
    }

    @Test
    fun `a non-reference language is prefixed with its own directory`() {
        assertThat(HreflangAlternates.hrefExpression("de", "\${hreflangPage}", defaultLanguage))
            .isEqualTo("\${config.site_host} + 'de/' + \${hreflangPage}")
    }

    @Test
    fun `the reference language resolves at the site root`() {
        assertThat(HreflangAlternates.hrefExpression("fr", "\${hreflangPage}", defaultLanguage))
            .isEqualTo("\${config.site_host} + \${hreflangPage}")
    }

    @Test
    fun `the optional guard applies to every non-reference alternate`() {
        val guard = "\${content.uri != null}"
        val guarded =
            alternateLines(
                HreflangAlternates.headerBlock(languages, defaultLanguage, alternateGuardExpression = guard),
            ).filter { it.contains("th:unless") }

        assertThat(guarded).hasSize(languages.size - 1)
    }

    @Test
    fun `no guard is emitted when none is provided`() {
        val lines = alternateLines(HreflangAlternates.headerBlock(languages, defaultLanguage))

        assertThat(lines).noneMatch { it.contains("th:unless") }
    }

    @Test
    fun `the sitemap block uses xhtml links for every language`() {
        val lines = alternateLines(HreflangAlternates.sitemapBlock(languages, defaultLanguage))

        assertThat(lines).hasSize(languages.size + 1)
        assertThat(lines.joinToString("\n")).contains("<xhtml:link rel=\"alternate\" hreflang=\"fa\"")
        assertThat(lines.joinToString("\n")).doesNotContain("th:unless")
    }
}
