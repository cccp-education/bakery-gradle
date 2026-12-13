package bakery.i18n.chrome

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d — the shared chrome traversal: reference + variants,
 * missing variant skipped (partial corpus), missing template ignored, Ink
 * Economy no-op, and the `write = false` dry pass.
 */
class ChromeTreeApplierTest {
    private fun site(
        root: File,
        languages: List<String>,
        template: String = "post.thyme",
        content: String = "<h1>Bonjour</h1>",
    ): File {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/$template").writeText(content)
        languages.forEach { language ->
            bake.resolve("i18n/$language/templates").mkdirs()
            bake.resolve("i18n/$language/templates/$template").writeText(content)
        }
        return bake
    }

    private fun rewrite(
        template: String,
        language: String,
    ) = template.replace("Bonjour", "Hello-$language")

    @Test
    fun `rewrites the reference and every variant`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en", "ar"))
        val applier = ChromeTreeApplier(VariantLayout(bake), defaultLanguage = "fr")

        val report = applier.apply(listOf("fr", "en", "ar"), listOf("post.thyme"), ::rewrite)

        assertThat(report.changed)
            .containsExactly("templates/post.thyme", "i18n/en/templates/post.thyme", "i18n/ar/templates/post.thyme")
        assertThat(report.skipped).isEmpty()
        assertThat(bake.resolve("i18n/en/templates/post.thyme").readText()).contains("Hello-en")
        assertThat(bake.resolve("templates/post.thyme").readText()).contains("Hello-fr")
    }

    @Test
    fun `skips a language whose variant directory is absent`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val applier = ChromeTreeApplier(VariantLayout(bake), defaultLanguage = "fr")

        val report = applier.apply(listOf("fr", "en", "ar"), listOf("post.thyme"), ::rewrite)

        assertThat(report.skipped).containsExactly("ar")
        assertThat(report.inspected).hasSize(2)
    }

    @Test
    fun `ignores a template the surface does not ship`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val applier = ChromeTreeApplier(VariantLayout(bake), defaultLanguage = "fr")

        val report = applier.apply(listOf("fr", "en"), listOf("post.thyme", "tags.thyme"), ::rewrite)

        assertThat(report.inspected).hasSize(2)
        assertThat(report.isSuccess).isTrue
    }

    @Test
    fun `a second run is a strict no-op`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val applier = ChromeTreeApplier(VariantLayout(bake), defaultLanguage = "fr")
        applier.apply(listOf("fr", "en"), listOf("post.thyme"), ::rewrite)

        val report = applier.apply(listOf("fr", "en"), listOf("post.thyme"), ::rewrite)

        assertThat(report.changed).isEmpty()
        assertThat(report.unchanged).hasSize(2)
    }

    @Test
    fun `a dry pass reports without writing`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val applier = ChromeTreeApplier(VariantLayout(bake), defaultLanguage = "fr", write = false)

        val report = applier.apply(listOf("fr", "en"), listOf("post.thyme"), ::rewrite)

        assertThat(report.changed).hasSize(2)
        assertThat(bake.resolve("templates/post.thyme").readText()).contains("Bonjour")
        assertThat(bake.resolve("i18n/en/templates/post.thyme").readText()).contains("Bonjour")
    }

    @Test
    fun `a mono-template surface reports a language missing its template as skipped`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        bake.resolve("i18n/ar/templates").mkdirs()
        val applier =
            ChromeTreeApplier(
                VariantLayout(bake),
                defaultLanguage = "fr",
                skipWhenTemplateMissing = true,
            )

        val report = applier.apply(listOf("fr", "en", "ar"), listOf("post.thyme"), ::rewrite)

        assertThat(report.changed).hasSize(2)
        assertThat(report.skipped).containsExactly("ar")
    }

    @Test
    fun `a header-like surface visits only its variants`(
        @TempDir root: File,
    ) {
        val bake = site(root, listOf("en"))
        val applier =
            ChromeTreeApplier(
                VariantLayout(bake),
                defaultLanguage = "fr",
                includeReference = false,
            )

        val report = applier.apply(listOf("fr", "en"), listOf("post.thyme"), ::rewrite)

        assertThat(report.changed).containsExactly("i18n/en/templates/post.thyme")
        assertThat(bake.resolve("templates/post.thyme").readText()).contains("Bonjour")
    }
}
