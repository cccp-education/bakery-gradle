package bakery.image

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ImageConfigAndScannerTest {
    @Test
    fun `yaml values win over untouched dsl defaults`() {
        val yaml = ImagesConfig(enabled = true, provider = "gemini", style = "photo")

        val resolved = ImagesConfigResolver.resolve(emptyMap(), ImagesDsl(), yaml)

        assertThat(resolved.enabled).isTrue()
        assertThat(resolved.provider).isEqualTo("gemini")
        assertThat(resolved.style).isEqualTo("photo")
    }

    @Test
    fun `cli overrides the provider`() {
        val resolved =
            ImagesConfigResolver.resolve(
                mapOf("bakery.images.provider" to "pollinations"),
                ImagesDsl(),
                ImagesConfig(),
            )

        assertThat(resolved.provider).isEqualTo("pollinations")
    }

    @Test
    fun `cli overrides the qwen base url`() {
        val resolved =
            ImagesConfigResolver.resolve(
                mapOf("bakery.images.qwenBaseUrl" to "http://127.0.0.1:9/models"),
                ImagesDsl(),
                ImagesConfig(),
            )

        assertThat(resolved.qwenBaseUrl).isEqualTo("http://127.0.0.1:9/models")
    }

    @Test
    fun `dsl provider order is parsed as csv`() {
        val dsl = ImagesDsl().apply { providerOrder = "gemini,pollinations" }

        val resolved = ImagesConfigResolver.resolve(emptyMap(), dsl, ImagesConfig())

        assertThat(resolved.providerOrder).containsExactly("gemini", "pollinations")
    }

    @Test
    fun `scanner reads frontmatter and skips index pages`(
        @TempDir dir: File,
    ) {
        val content = File(dir, "content")
        File(content, "blog").mkdirs()
        File(content, "blog/a.adoc").writeText(
            """
            = A title
            :summary: Short summary
            :tags: kotlin, gradle

            Body
            """.trimIndent(),
        )
        File(content, "blog/index.adoc").writeText("= Index\n")
        File(content, "blog/b.html").writeText("<h1>not scanned</h1>")

        val articles = ArticleScanner.scan(content, "fr")

        assertThat(articles).hasSize(1)
        assertThat(articles.single().uri).isEqualTo("/blog/a.html")
        assertThat(articles.single().title).isEqualTo("A title")
        assertThat(articles.single().summary).isEqualTo("Short summary")
        assertThat(articles.single().tags).containsExactly("kotlin", "gradle")
    }

    @Test
    fun `scanner reads jbake-prefixed tags used by real sites`(
        @TempDir dir: File,
    ) {
        val content = File(dir, "content")
        File(content, "blog").mkdirs()
        File(content, "blog/b.adoc").writeText(
            """
            = B title
            @cheroliv
            2019-08-16
            :jbake-type: post
            :jbake-status: published
            :jbake-tags: blog, méthodologie, projet
            :jbake-summary: A real frontmatter summary
            :jbake-description: unused fallback

            Body
            """.trimIndent(),
        )

        val articles = ArticleScanner.scan(content, "fr")

        assertThat(articles).hasSize(1)
        assertThat(articles.single().tags).containsExactly("blog", "méthodologie", "projet")
        assertThat(articles.single().summary).isEqualTo("A real frontmatter summary")
    }
}
