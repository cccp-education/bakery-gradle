package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the coverage audit: the reference article set is
 * walked once, each declared language is diffed against it, and a language with
 * no variant directory is fully missing.
 */
class LanguageCoverageAuditorTest {
    @Test
    fun `reports present and missing articles per language`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")
        bake.resolve("content/blog").mkdirs()
        bake.resolve("content/blog/a.adoc").writeText("= A")
        bake.resolve("content/blog/b.adoc").writeText("= B")
        bake.resolve("i18n/en/content/blog").mkdirs()
        bake.resolve("i18n/en/content/blog/a.adoc").writeText("= A")

        val coverage =
            LanguageCoverageAuditor.audit(
                layout = VariantLayout(bake),
                supportedLanguages = listOf("fr", "en", "ar"),
                referenceLanguage = "fr",
            )

        assertThat(coverage).hasSize(2)
        assertThat(coverage.first { it.language == "en" })
            .isEqualTo(LanguageCoverage("en", total = 2, present = 1, missing = listOf("b.adoc")))
        assertThat(coverage.first { it.language == "ar" }.isComplete).isFalse
        assertThat(coverage.first { it.language == "ar" }.ratio).isZero
    }

    @Test
    fun `an absent reference blog measures nothing`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")

        val coverage =
            LanguageCoverageAuditor.audit(VariantLayout(bake), listOf("fr", "en"), "fr")

        assertThat(coverage).isEmpty()
    }
}
