package bakery.i18n.model

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9b — the mode/layout contract: `auto` maps the detected
 * layout, an explicit mode must match the tree, and a declared dictionary must
 * exist. No site configuration is touched; the filesystem is the fixture.
 */
class SiteModelResolverTest {
    private val supported = listOf("en", "fr", "ar")

    private fun bakeWithVariant(
        root: File,
        language: String = "en",
    ): File {
        val bake = root.resolve("jbake")
        bake.resolve("i18n/$language/content").mkdirs()
        return bake
    }

    private fun projectWithDictionary(
        root: File,
        name: String = "i18n.js",
    ): File {
        root.resolve("maquette/js").mkdirs()
        root.resolve("maquette/js/$name").writeText("// dictionary")
        return root
    }

    @Test
    fun `auto maps a variant tree to baked`(
        @TempDir root: File,
    ) {
        val bake = bakeWithVariant(root)

        val model = SiteModelResolver.resolve(I18nSettings(), root, bake, supported)

        assertThat(model.mode).isEqualTo(I18nMode.BAKED)
        assertThat(model.layout).isEqualTo(SiteLayout.VARIANTS)
        assertThat(model.languages).isEqualTo(supported)
        assertThat(model.dictionaries).isEmpty()
    }

    @Test
    fun `auto maps client dictionaries to client`(
        @TempDir root: File,
    ) {
        projectWithDictionary(root, "i18n-content.js")
        val bake = root.resolve("jbake").apply { mkdirs() }

        val model = SiteModelResolver.resolve(I18nSettings(), root, bake, supported)

        assertThat(model.mode).isEqualTo(I18nMode.CLIENT)
        assertThat(model.layout).isEqualTo(SiteLayout.SINGLE_TREE)
        assertThat(model.dictionaries).containsExactly("maquette/js/i18n-content.js")
    }

    @Test
    fun `auto maps an empty tree to none`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake").apply { mkdirs() }

        val model = SiteModelResolver.resolve(I18nSettings(), root, bake, supported)

        assertThat(model.mode).isEqualTo(I18nMode.NONE)
        assertThat(model.layout).isEqualTo(SiteLayout.NONE)
    }

    @Test
    fun `an explicit baked mode requires variants`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake").apply { mkdirs() }

        assertThat(
            runCatching {
                SiteModelResolver.resolve(I18nSettings(mode = I18nMode.BAKED), root, bake, supported)
            }.exceptionOrNull()?.message,
        ).contains("i18n.mode=baked requires")
    }

    @Test
    fun `an explicit client mode requires dictionaries`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake").apply { mkdirs() }

        assertThat(
            runCatching {
                SiteModelResolver.resolve(I18nSettings(mode = I18nMode.CLIENT), root, bake, supported)
            }.exceptionOrNull()?.message,
        ).contains("i18n.mode=client requires")
    }

    @Test
    fun `none contradicts a variant tree`(
        @TempDir root: File,
    ) {
        val bake = bakeWithVariant(root)

        assertThat(
            runCatching {
                SiteModelResolver.resolve(I18nSettings(mode = I18nMode.NONE), root, bake, supported)
            }.exceptionOrNull()?.message,
        ).contains("i18n.mode=none contradicts")
    }

    @Test
    fun `a declared dictionary must exist`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake").apply { mkdirs() }

        assertThat(
            runCatching {
                SiteModelResolver.resolve(
                    I18nSettings(mode = I18nMode.CLIENT, dictionaries = listOf("missing/i18n.js")),
                    root,
                    bake,
                    supported,
                )
            }.exceptionOrNull()?.message,
        ).contains("declares missing file")
    }

    @Test
    fun `the declared language set wins over the fallback`(
        @TempDir root: File,
    ) {
        val bake = bakeWithVariant(root)

        val model =
            SiteModelResolver.resolve(I18nSettings(languages = listOf("fr", "en")), root, bake, supported)

        assertThat(model.languages).containsExactly("fr", "en")
    }

    @Test
    fun `a malformed source language is rejected`(
        @TempDir root: File,
    ) {
        val bake = bakeWithVariant(root)

        assertThat(
            runCatching {
                SiteModelResolver.resolve(I18nSettings(sourceLanguage = "fra"), root, bake, supported)
            }.exceptionOrNull()?.message,
        ).contains("two-letter code")
    }

    @Test
    fun `the mode parser accepts the wire values case-insensitively`() {
        assertThat(I18nMode.from(" AUTO ")).isEqualTo(I18nMode.AUTO)
        assertThat(I18nMode.from("baked")).isEqualTo(I18nMode.BAKED)
        assertThat(I18nMode.from("Client")).isEqualTo(I18nMode.CLIENT)
        assertThat(I18nMode.from("none")).isEqualTo(I18nMode.NONE)
        assertThat(runCatching { I18nMode.from("hybrid") }.exceptionOrNull()?.message)
            .contains("Unknown i18n.mode 'hybrid'")
    }
}
