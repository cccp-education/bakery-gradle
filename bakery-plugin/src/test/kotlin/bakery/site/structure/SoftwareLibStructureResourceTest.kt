package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-8a — the `software-lib` resource (cccp.education
 * mode) is contract-valid, verifies and carries no private brand.
 */
class SoftwareLibStructureResourceTest {
    private val root: File = File(javaClass.getResource("/site-software-lib")!!.toURI())
    private val model: SiteStructureModel =
        SiteStructureYaml.parse(root.resolve("site.model.yml").readText())

    @Test
    fun `the model is valid and declares the software-lib mode`() {
        assertThat(model.mode).isEqualTo(SiteStructureMode.SOFTWARE_LIB)
        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
        assertThat(SiteStructureVerifier.verify(model, root, listOf("cccp", "cheroliv", "talaria")))
            .isEqualTo(SiteStructureVerification.Valid)
    }

    @Test
    fun `every declared template and content file exists`() {
        SiteStructureResourceAssertions.assertTemplates(root, model)
        SiteStructureResourceAssertions.assertContent(root, model)
    }

    @Test
    fun `the templates read the brand from configuration`() {
        listOf("header.thyme", "menu.thyme", "index.thyme").forEach { name ->
            assertThat(root.resolve("templates/$name").readText())
                .describedAs("%s must read config.site_name", name)
                .contains("config.site_name")
        }
    }

    @Test
    fun `no private value leaks into the resource`() {
        SiteStructureResourceAssertions.assertNoLeak(root, listOf("cccp", "cheroliv", "talaria", "magic-stick"))
    }
}
