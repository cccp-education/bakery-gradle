package bakery.seo

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SitemapDocumentTest {
    private val languages = listOf("fr", "en", "de", "fa")
    private val defaultLanguage = "fr"
    private val noMirror = "\${!content.uri.contains('/mirror/')}"

    @Test
    fun `the reference sitemap lists the root URLs`() {
        val xml = SitemapDocument.render("fr", languages, defaultLanguage)

        assertThat(xml).contains("<loc th:text=\"\${config.site_host} + \${content.uri}\">loc</loc>")
    }

    @Test
    fun `a variant sitemap lists its own prefixed URLs`() {
        val xml = SitemapDocument.render("de", languages, defaultLanguage)

        assertThat(xml).contains("\${config.site_host} + 'de/' + \${content.uri}")
        assertThat(xml).doesNotContain("<loc th:text=\"\${config.site_host} + \${content.uri}\">")
    }

    @Test
    fun `every sitemap declares the alternate set of all languages`() {
        val xml = SitemapDocument.render("fa", languages, defaultLanguage)

        languages.forEach { language ->
            assertThat(xml).contains("xhtml:link rel=\"alternate\" hreflang=\"$language\"")
        }
        assertThat(xml).contains("hreflang=\"x-default\"")
    }

    @Test
    fun `the caller filter is applied to every url`() {
        val xml =
            SitemapDocument.render(
                language = "en",
                languages = languages,
                defaultLanguage = defaultLanguage,
                recordFilterExpression = noMirror,
            )

        assertThat(xml).contains("th:if=\"$noMirror\"")
    }

    @Test
    fun `the document keeps the published-content loop and the xhtml namespace`() {
        val xml = SitemapDocument.render("en", languages, defaultLanguage)

        assertThat(xml).contains("th:each=\"content: \${published_content}\"")
        assertThat(xml).contains("xmlns:xhtml=\"http://www.w3.org/1999/xhtml\"")
        assertThat(xml).contains("xmlns:th=\"http://www.thymeleaf.org\"")
    }

    @Test
    fun `an unknown language is refused`() {
        val failure =
            runCatching { SitemapDocument.render("xx", languages, defaultLanguage) }

        assertThat(failure.isFailure).isTrue()
    }
}
