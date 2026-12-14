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
        val names = model.templates.required + model.templates.fragments

        names.forEach { name ->
            assertThat(root.resolve("templates/$name.thyme"))
                .describedAs("template %s", name)
                .exists()
        }
    }

    @Test
    fun `every declared content file exists`() {
        model.sections.mapNotNull { it.content }.forEach { content ->
            assertThat(root.resolve("content/$content"))
                .describedAs("content %s", content)
                .exists()
        }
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
        val report =
            SiteStructurePrivacyGuard.scanDirectory(
                root = root,
                forbiddenTerms = listOf("cheroliv"),
                maxTextLength = SiteStructurePrivacyGuard.DEFAULT_MAX_TEXT_LENGTH,
            )

        assertThat(report)
            .describedAs("privacy findings: %s", report)
            .isEqualTo(SiteStructurePrivacyReport.Clean)
    }
}
