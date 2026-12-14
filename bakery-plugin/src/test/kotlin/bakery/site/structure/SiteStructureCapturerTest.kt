package bakery.site.structure

import bakery.i18n.model.I18nMode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SiteStructureCapturerTest {
    private fun write(
        root: File,
        path: String,
        text: String = "",
    ) {
        root.resolve(path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun blogProperties() =
        """
        content.folder=content
        template.folder=templates
        asset.folder=assets
        template.blog.file=blog.thyme
        template.post.file=post.thyme
        template.page.file=page.thyme
        """.trimIndent()

    private fun writeBlogSite(root: File) {
        write(root, "jbake/jbake.properties", blogProperties())
        listOf("index", "page", "post", "blog", "header", "menu", "footer").forEach {
            write(root, "jbake/templates/$it.thyme", "<html/>")
        }
        write(root, "jbake/content/about.adoc", "= About\n\nTOP-SECRET-PROSE")
        write(root, "jbake/content/blog.adoc", "= Blog")
        write(root, "jbake/content/blog/0001-demo.adoc", "= Demo")
    }

    @Test
    fun `captures a blog skeleton without reading content bodies`(
        @TempDir root: File,
    ) {
        writeBlogSite(root)

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.BLOG,
                    sourceLanguage = "en",
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Captured::class.java)
        val captured = result as SiteStructureCaptureResult.Captured
        assertThat(captured.model.mode).isEqualTo(SiteStructureMode.BLOG)
        assertThat(captured.model.structure.bakeRoot).isEqualTo("jbake")
        assertThat(captured.model.i18n.mode).isEqualTo(I18nMode.NONE)
        assertThat(captured.model.sections.map { it.path })
            .containsExactlyInAnyOrder("", "about", "blog", "blog/0001-demo")
        assertThat(captured.model.sections.associate { it.path to it.type })
            .containsEntry("about", "page")
            .containsEntry("blog", "blog")
            .containsEntry("blog/0001-demo", "post")
        assertThat(captured.model.templates.required).contains("header", "page", "blog")
        assertThat(captured.notes.joinToString()).contains("content bodies were not read")
        assertThat(SiteStructureYaml.serialize(captured.model)).doesNotContain("TOP-SECRET-PROSE")
    }

    @Test
    fun `captures client dictionaries`(
        @TempDir root: File,
    ) {
        writeBlogSite(root)
        write(root, "maquette/js/i18n.js", "window.SITE_I18N = {};")

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.POS,
                    sourceLanguage = "en",
                    languages = listOf("en", "fr"),
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Captured::class.java)
        val model = (result as SiteStructureCaptureResult.Captured).model
        assertThat(model.i18n.mode).isEqualTo(I18nMode.CLIENT)
        assertThat(model.i18n.languages).containsExactly("en", "fr")
        assertThat(model.i18n.dictionaries).containsExactly("maquette/js/i18n.js")
    }

    @Test
    fun `captures baked variants`(
        @TempDir root: File,
    ) {
        writeBlogSite(root)
        root.resolve("jbake/i18n/en/content").mkdirs()
        root.resolve("jbake/i18n/fr/content").mkdirs()

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.PERSONAL_BRAND,
                    sourceLanguage = "en",
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Captured::class.java)
        val model = (result as SiteStructureCaptureResult.Captured).model
        assertThat(model.i18n.mode).isEqualTo(I18nMode.BAKED)
        assertThat(model.i18n.languages).containsExactly("en", "fr")
        assertThat(model.i18n.dictionaries).isEmpty()
    }

    @Test
    fun `applies type overrides to ambiguous content`(
        @TempDir root: File,
    ) {
        write(root, "jbake/jbake.properties", blogProperties() + "\ntemplate.offer.file=offer.thyme")
        listOf("index", "page", "offer", "header", "menu", "footer").forEach {
            write(root, "jbake/templates/$it.thyme", "<html/>")
        }
        write(root, "jbake/content/catalog/sample-offer.adoc", "= Sample offer")

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.POS,
                    sourceLanguage = "en",
                    typeOverrides = mapOf("catalog/sample-offer" to "offer"),
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Captured::class.java)
        val model = (result as SiteStructureCaptureResult.Captured).model
        val section = model.sections.single { it.path == "catalog/sample-offer" }
        assertThat(section.type).isEqualTo("offer")
        assertThat(section.template).isEqualTo("offer")
    }

    @Test
    fun `rejects a site with no templates`(
        @TempDir root: File,
    ) {
        write(root, "jbake/jbake.properties", blogProperties())
        write(root, "jbake/content/about.adoc", "= About")

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.BLOG,
                    sourceLanguage = "en",
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Rejected::class.java)
        val rejected = result as SiteStructureCaptureResult.Rejected
        assertThat(rejected.findings).anyMatch { it.contains("templates.required") }
    }

    @Test
    fun `rejects a captured path that carries a forbidden term`(
        @TempDir root: File,
    ) {
        writeBlogSite(root)
        write(root, "jbake/content/cheroliv-note.adoc", "= Note")

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.PERSONAL_BRAND,
                    sourceLanguage = "en",
                    forbiddenTerms = listOf("cheroliv"),
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Rejected::class.java)
        val rejected = result as SiteStructureCaptureResult.Rejected
        assertThat(rejected.findings).anyMatch { it.contains("FORBIDDEN_TERM") }
    }

    @Test
    fun `captures the shipped personal-brand resource`() {
        val root = File(javaClass.getResource("/site-personal-brand")!!.toURI())

        val result =
            SiteStructureCapturer.capture(
                SiteStructureCaptureRequest(
                    siteRoot = root,
                    mode = SiteStructureMode.PERSONAL_BRAND,
                    sourceLanguage = "en",
                    forbiddenTerms = listOf("cheroliv"),
                ),
            )

        assertThat(result).isInstanceOf(SiteStructureCaptureResult.Captured::class.java)
        val model = (result as SiteStructureCaptureResult.Captured).model
        assertThat(model.mode).isEqualTo(SiteStructureMode.PERSONAL_BRAND)
        assertThat(model.i18n.mode).isEqualTo(I18nMode.BAKED)
        assertThat(model.sections).isNotEmpty()
        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
    }
}
