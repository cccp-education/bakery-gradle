package bakery.image

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * BKY-ARTICLE-IMAGES — the card `<img src>` and the cached asset must join the
 * language segment and the article URI with a `/`.
 *
 * JBake exposes `post.uri` **without** a leading slash (`blog/a.html`). The
 * first implementation concatenated `'og-images/' + site_language + post.uri`,
 * which produced `og-images/frblog/a.png` while the task writes
 * `og-images/fr/blog/a.png` — every card silently fell back to the placeholder.
 * This guard pins the separator so the regression cannot come back.
 */
class ArticleImageTemplateGuardTest {
    @Test
    fun `card image path separates the language from the article uri`() {
        for (template in listOf("blog_section.thyme", "blog.thyme")) {
            val text = javaClass.getResource("/site/templates/$template")!!.readText()
            val srcLine = text.lines().first { it.contains("og-images/") && it.contains("post.uri") }

            assertThat(srcLine)
                .withFailMessage("Expected a '/' separator between site_language and post.uri in %s", template)
                .contains("config.site_language + '/' + post.uri")
        }
    }
}
