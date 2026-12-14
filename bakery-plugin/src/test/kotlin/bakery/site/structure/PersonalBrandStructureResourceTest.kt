package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-2 — the `personal-brand` structure resource is a
 * data-free JBake mode: its model validates, every declared template/content
 * exists, and no private value leaks into the fixture.
 */
class PersonalBrandStructureResourceTest {
    private val root: File = File(javaClass.getResource("/site-personal-brand")!!.toURI())
    private val model: SiteStructureModel =
        SiteStructureYaml.parse(root.resolve("site.model.yml").readText())

    @Test
    fun `the model is valid and declares the personal-brand mode`() {
        assertThat(model.mode).isEqualTo(SiteStructureMode.PERSONAL_BRAND)
        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `every declared template exists`() {
        SiteStructureResourceAssertions.assertTemplates(root, model)
    }

    @Test
    fun `every declared content file exists`() {
        SiteStructureResourceAssertions.assertContent(root, model)
    }

    @Test
    fun `the templates read the brand from configuration`() {
        listOf("header.thyme", "menu.thyme", "hero_section.thyme").forEach { name ->
            assertThat(root.resolve("templates/$name").readText())
                .describedAs("%s must read config.site_name", name)
                .contains("config.site_name")
        }
    }

    @Test
    fun `no private value leaks into the resource`() {
        SiteStructureResourceAssertions.assertNoLeak(root, listOf("cheroliv"))
    }
}
