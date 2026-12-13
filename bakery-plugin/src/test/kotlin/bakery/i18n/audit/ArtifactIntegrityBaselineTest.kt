package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the documented artifact baseline: parse/render
 * round-trip, per-triple permission, and the scanner that feeds it from a baked
 * tree.
 */
class ArtifactIntegrityBaselineTest {
    @Test
    fun `parse and render round-trip deterministically`() {
        val text = "en|toc-macro-lost|b.adoc,a.adoc\n# a comment\nar|wrong-script|2019/0001.adoc\n"

        val baseline = ArtifactIntegrityBaseline.parse(text)

        assertThat(baseline.permits("en", "toc-macro-lost", "a.adoc")).isTrue
        assertThat(baseline.permits("en", "toc-macro-lost", "c.adoc")).isFalse
        assertThat(baseline.permits("ar", "wrong-script", "2019/0001.adoc")).isTrue
        val entries =
            listOf(
                ArtifactIntegrityEntry("en", "b.adoc", "toc-macro-lost"),
                ArtifactIntegrityEntry("en", "a.adoc", "toc-macro-lost"),
                ArtifactIntegrityEntry("ar", "2019/0001.adoc", "wrong-script"),
            )
        assertThat(ArtifactIntegrityBaseline.render(entries))
            .isEqualTo("ar|wrong-script|2019/0001.adoc\nen|toc-macro-lost|a.adoc,b.adoc\n")
    }

    @Test
    fun `ignores malformed lines and empty resources`() {
        assertThat(ArtifactIntegrityBaseline.parse("").entries()).isEmpty()
        assertThat(ArtifactIntegrityBaseline.parse("garbage\nen|kind|\n").entries()).isEmpty()
    }

    @Test
    fun `an absent resource is an empty baseline`() {
        assertThat(ArtifactIntegrityBaseline.load("no/such/baseline.txt").entries()).isEmpty()
    }

    @Test
    fun `scans only the variant articles that exist`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")
        bake.resolve("content/blog").mkdirs()
        bake.resolve("content/blog/kept.adoc").writeText("= Kept\n\ntoc::[]\n")
        bake.resolve("content/blog/lost.adoc").writeText("= Lost\n\ntoc::[]\n")
        bake.resolve("i18n/en/content/blog").mkdirs()
        bake.resolve("i18n/en/content/blog/kept.adoc").writeText("= Kept\n\ntik::[]\n")

        val entries =
            ArtifactIntegrityScanner.scan(
                layout = VariantLayout(bake),
                languages = listOf("fr", "en", "ar"),
                referenceLanguage = "fr",
            )

        assertThat(entries)
            .containsExactly(ArtifactIntegrityEntry("en", "kept.adoc", "toc-macro-lost"))
    }
}
