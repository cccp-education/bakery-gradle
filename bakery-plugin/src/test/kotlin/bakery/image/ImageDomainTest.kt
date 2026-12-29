package bakery.image

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ImageDomainTest {
    private fun article(
        uri: String,
        title: String = "Title $uri",
    ) = ArticleImage(uri = uri, title = title, summary = "Summary", tags = listOf("kotlin", "gradle"))

    @Test
    fun `homepage scope keeps the first three articles`() {
        val articles = (1..10).map { article("/blog/$it.html") }

        val selected = ArticleImagePlanner.select(articles, "homepage", 25)

        assertThat(selected).hasSize(3)
    }

    @Test
    fun `all scope is capped by maxPerRun`() {
        val articles = (1..10).map { article("/blog/$it.html") }

        val selected = ArticleImagePlanner.select(articles, "all", 4)

        assertThat(selected).hasSize(4)
    }

    @Test
    fun `non positive maxPerRun selects nothing`() {
        assertThat(ArticleImagePlanner.select(listOf(article("/a.html")), "all", 0)).isEmpty()
    }

    @Test
    fun `prompt contains title tags and style and is deterministic`() {
        val first = ImagePromptBuilder.build(article("/a.html", "Kotlin DSL"), "flat editorial")
        val second = ImagePromptBuilder.build(article("/a.html", "Kotlin DSL"), "flat editorial")

        assertThat(first).isEqualTo(second)
        assertThat(first).contains("Kotlin DSL")
        assertThat(first).contains("kotlin, gradle")
        assertThat(first).contains("flat editorial")
        assertThat(first).contains("No text")
    }

    @Test
    fun `cache key is stable and sensitive to model and seed`() {
        val base = ImageCacheKey.forRequest("p", "m", 1024, 1024, 1L)

        assertThat(ImageCacheKey.forRequest("p", "m", 1024, 1024, 1L)).isEqualTo(base)
        assertThat(ImageCacheKey.forRequest("p", "other", 1024, 1024, 1L)).isNotEqualTo(base)
        assertThat(ImageCacheKey.forRequest("p", "m", 1024, 1024, 2L)).isNotEqualTo(base)
    }

    @Test
    fun `manifest round trips through a json file`(
        @TempDir dir: File,
    ) {
        val file = File(dir, "manifest.json")
        val asset =
            GeneratedImageAsset(
                uri = "/blog/a.html",
                relativePath = "og-images/fr/blog/a.png",
                promptHash = "abc",
                seed = 7,
                provider = "pollinations",
                model = "flux",
                bytes = 42,
            )

        ImageManifestStore.write(file, ImageManifest(entries = mapOf(asset.uri to asset)))
        val read = ImageManifestStore.read(file)

        assertThat(read.entries).containsKey(asset.uri)
        assertThat(read.entries.getValue(asset.uri).provider).isEqualTo("pollinations")
    }
}
