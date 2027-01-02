package bakery.image

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AttributionCreditTest {
    private fun sidecarJson(
        license: String = "CC_BY",
        author: String = "Jane Doe",
        licenseUrl: String = "https://creativecommons.org/licenses/by/4.0/",
    ): String =
        """
        {
          "bank": "unsplash",
          "candidateId": "cand-1",
          "title": "Kotlin Gradle",
          "author": "$author",
          "license": "$license",
          "licenseUrl": "$licenseUrl",
          "sourcePageUrl": "https://example.org/photo/1",
          "downloadUrl": "https://example.org/photo/1.jpg",
          "authorProfileUrl": "https://example.org/jane",
          "downloadLocationUrl": ""
        }
        """.trimIndent()

    @Test
    fun `reads the sibling attribution sidecar and validates a CC BY credit`() {
        val image = File("blog/a.png")

        assertThat(ArticleImageAttributionReader.sidecarFileFor(image))
            .isEqualTo(File("blog/a.attribution.json"))

        val credit = ArticleImageAttributionReader.parse(sidecarJson())

        assertThat(credit).isNotNull
        assertThat(credit!!.bank).isEqualTo("unsplash")
        assertThat(credit.author).isEqualTo("Jane Doe")
        assertThat(credit.license).isEqualTo("CC_BY")
        assertThat(credit.downloadLocationUrl).isNull()
        assertThat(credit.requiresAttribution()).isTrue()
        assertThat(ArticleImageAttributionReader.validate(credit)).isEmpty()
    }

    @Test
    fun `missing sidecar is a backward compatible no-op`(
        @TempDir dir: File,
    ) {
        val image = File(dir, "og-images/fr/blog/a.png")
        image.parentFile.mkdirs()
        image.writeBytes(byteArrayOf(1, 2, 3))

        assertThat(ArticleImageAttributionReader.read(image)).isNull()
    }

    @Test
    fun `read loads the sidecar sitting next to the image`(
        @TempDir dir: File,
    ) {
        val image = File(dir, "a.png")
        image.writeText("png")
        ArticleImageAttributionReader.sidecarFileFor(image).writeText(sidecarJson())

        val credit = ArticleImageAttributionReader.read(image)

        assertThat(credit).isNotNull
        assertThat(credit!!.candidateId).isEqualTo("cand-1")
    }

    @Test
    fun `malformed json or unknown licence parses to null`() {
        assertThat(ArticleImageAttributionReader.parse("not json")).isNull()
        assertThat(ArticleImageAttributionReader.parse("[]")).isNull()
        assertThat(ArticleImageAttributionReader.parse(sidecarJson(license = "UNKNOWN"))).isNull()
    }

    @Test
    fun `validation reports missing fields and attribution requirements`() {
        val credit =
            AttributionCredit(
                bank = "",
                candidateId = "",
                title = "T",
                author = "",
                license = "CC_BY",
                licenseUrl = null,
                sourcePageUrl = "",
                downloadUrl = "",
            )

        assertThat(ArticleImageAttributionReader.validate(credit))
            .containsExactly(
                "missing bank",
                "missing candidateId",
                "missing sourcePageUrl",
                "missing downloadUrl",
                "missing author",
                "missing licenseUrl",
            )
    }

    @Test
    fun `attribution free licences do not require author or licence url`() {
        val credit = ArticleImageAttributionReader.parse(sidecarJson(license = "CC0", author = "", licenseUrl = ""))!!

        assertThat(credit.requiresAttribution()).isFalse()
        assertThat(ArticleImageAttributionReader.validate(credit)).isEmpty()
    }

    @Test
    fun `credit line and html are deterministic and html escaped`() {
        val credit = ArticleImageAttributionReader.parse(sidecarJson(author = "Jane <Doe>"))!!

        assertThat(credit.line())
            .isEqualTo("Image: Kotlin Gradle — Jane <Doe> (CC_BY (https://creativecommons.org/licenses/by/4.0/)) — https://example.org/photo/1")
        assertThat(credit.html())
            .contains("""<span class="image-credit">""")
            .contains("""href="https://example.org/photo/1"""")
            .contains("""href="https://example.org/jane"""")
            .contains("Jane &lt;Doe&gt;")
            .contains("""href="https://creativecommons.org/licenses/by/4.0/"""")
    }

    @Test
    fun `manifest round trips an optional attribution additively`(
        @TempDir dir: File,
    ) {
        val file = File(dir, "manifest.json")
        val attribution = ArticleImageAttributionReader.parse(sidecarJson())!!
        val asset =
            GeneratedImageAsset(
                uri = "/blog/a.html",
                relativePath = "og-images/fr/blog/a.png",
                promptHash = "abc",
                seed = 7,
                provider = "source",
                model = "bank",
                bytes = 42,
                attribution = attribution,
            )
        val legacy =
            GeneratedImageAsset(
                uri = "/blog/b.html",
                relativePath = "og-images/fr/blog/b.png",
                promptHash = "def",
                seed = 8,
                provider = "pollinations",
                model = "flux",
                bytes = 12,
            )

        ImageManifestStore.write(file, ImageManifest(entries = mapOf(asset.uri to asset, legacy.uri to legacy)))
        val read = ImageManifestStore.read(file)

        assertThat(read.entries).containsKeys(asset.uri, legacy.uri)
        assertThat(read.entries.getValue(asset.uri).attribution).isEqualTo(attribution)
        assertThat(read.entries.getValue(legacy.uri).attribution).isNull()
    }
}
