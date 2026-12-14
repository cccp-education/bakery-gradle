package bakery.site.structure

import bakery.i18n.model.I18nMode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-3 — the `pos` structure resource (talaria.school)
 * declares the `client` i18n mode, a dictionary, a catalog/offer/checkout
 * skeleton and no private data.
 */
class PosStructureResourceTest {
    private val root: File = File(javaClass.getResource("/site-pos")!!.toURI())
    private val model: SiteStructureModel =
        SiteStructureYaml.parse(root.resolve("site.model.yml").readText())

    @Test
    fun `the model is valid and declares the pos mode`() {
        assertThat(model.mode).isEqualTo(SiteStructureMode.POS)
        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `the client i18n mode declares its dictionary`() {
        assertThat(model.i18n.mode).isEqualTo(I18nMode.CLIENT)
        assertThat(model.i18n.dictionaries).containsExactly("maquette/js/i18n.js")
        SiteStructureResourceAssertions.assertDictionaries(root, model)
        assertThat(root.resolve("maquette/js/i18n.js").readText())
            .contains("en:")
            .contains("fr:")
    }

    @Test
    fun `every declared template and content file exists`() {
        SiteStructureResourceAssertions.assertTemplates(root, model)
        SiteStructureResourceAssertions.assertContent(root, model)
    }

    @Test
    fun `the templates read the brand from configuration`() {
        listOf("header.thyme", "menu.thyme", "hero.thyme").forEach { name ->
            assertThat(root.resolve("templates/$name").readText())
                .describedAs("%s must read config.site_name", name)
                .contains("config.site_name")
        }
    }

    @Test
    fun `no private value leaks into the resource`() {
        SiteStructureResourceAssertions.assertNoLeak(root, listOf("talaria", "cheroliv"))
    }
}
