package bakery.seo

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class RobotsTxtTest {
    @Test
    fun `submits one sitemap per language with the reference first`() {
        val robots = RobotsTxt.render("https://example.test/", listOf("fr", "en", "de"), "fr")

        val sitemaps = robots.lines().filter { it.startsWith("Sitemap:") }
        assertThat(sitemaps).containsExactly(
            "Sitemap: https://example.test/sitemap.xml",
            "Sitemap: https://example.test/en/sitemap.xml",
            "Sitemap: https://example.test/de/sitemap.xml",
        )
    }

    @Test
    fun `requires a trailing slash on the host`() {
        assertThatThrownBy { RobotsTxt.render("https://example.test", listOf("fr"), "fr") }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
