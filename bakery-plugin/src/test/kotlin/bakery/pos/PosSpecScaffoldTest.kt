package bakery.pos

import bakery.site.structure.SiteStructureYaml
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * GBL-024 US-5 — the shipped `site-pos` scaffold must declare a complete,
 * data-free `pos:` contract. Without it, `generateSite -Pstructure=pos` would
 * scaffold a POS site whose guards run on a vacuous model.
 */
class PosSpecScaffoldTest {
    private val modelText: String by lazy {
        val stream =
            javaClass.getResourceAsStream("/site-pos/site.model.yml")
                ?: error("Missing scaffold resource site-pos/site.model.yml")
        stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `the scaffold declares a complete POS contract`() {
        val spec = SiteStructureYaml.parse(modelText).pos

        assertThat(spec).isNotNull
        assertThat(PosSpecValidator.validate(spec!!)).isEmpty()
    }

    @Test
    fun `the scaffold POS contract carries no site-specific data`() {
        val text = modelText.lowercase()

        assertThat(text).doesNotContain("talaria", "cheroliv", "fpa", "cda")
    }
}
