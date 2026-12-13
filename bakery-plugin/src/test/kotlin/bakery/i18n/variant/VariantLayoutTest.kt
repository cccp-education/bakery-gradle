package bakery.i18n.variant

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-9a — the layout contract consumed by a site: reference
 * tree, variants, blog subtree and the block work state. The members are relative
 * path resolutions only (no I/O), so they are asserted on a temp root.
 */
class VariantLayoutTest {
    @Test
    fun `resolves the reference tree under the bake root`(
        @TempDir root: File,
    ) {
        val layout = VariantLayout(root)

        assertThat(layout.bakeRoot).isEqualTo(root)
        assertThat(layout.referenceContent).isEqualTo(root.resolve("content"))
        assertThat(layout.referenceTemplates).isEqualTo(root.resolve("templates"))
        assertThat(layout.sharedAssets).isEqualTo(root.resolve("assets"))
        assertThat(layout.jbakeProperties).isEqualTo(root.resolve("jbake.properties"))
        assertThat(layout.i18nRoot).isEqualTo(root.resolve("i18n"))
    }

    @Test
    fun `resolves one variant, its content, templates, blog and work state`(
        @TempDir root: File,
    ) {
        val layout = VariantLayout(root)

        assertThat(layout.variant("en")).isEqualTo(root.resolve("i18n/en"))
        assertThat(layout.content("en")).isEqualTo(root.resolve("i18n/en/content"))
        assertThat(layout.templates("en")).isEqualTo(root.resolve("i18n/en/templates"))
        assertThat(layout.blog("en")).isEqualTo(root.resolve("i18n/en/content/blog"))
        assertThat(layout.blockChecksums("en"))
            .isEqualTo(root.resolve("i18n/en/.bakery-block-checksums"))
    }

    @Test
    fun `rejects a blank language`(
        @TempDir root: File,
    ) {
        val layout = VariantLayout(root)

        assertThat(runCatching { layout.variant(" ") }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
