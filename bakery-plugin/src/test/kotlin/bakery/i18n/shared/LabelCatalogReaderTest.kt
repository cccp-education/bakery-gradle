package bakery.i18n.shared

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-MODELS US-9c — the quoted-TSV loader: header slots, quoted trailing
 * spaces preserved, malformed catalogs rejected. The fixture is a test resource
 * (`i18n/label-catalog-test.tsv`), the path is site data.
 */
class LabelCatalogReaderTest {

    private val resource = "i18n/label-catalog-test.tsv"

    @Test
    fun `reads the catalog with quoted trailing spaces preserved`() {
        val catalog = LabelCatalogReader.read(resource)

        assertThat(catalog).containsOnlyKeys("fr", "en")
        assertThat(catalog.getValue("fr").getValue("slotA")).isEqualTo("Publié le ")
        assertThat(catalog.getValue("fr").getValue("slotB")).isEqualTo("Articles connexes")
        assertThat(catalog.getValue("en").getValue("slotA")).isEqualTo("Published on ")
    }

    @Test
    fun `a missing resource fails with the path`() {
        assertThat(runCatching { LabelCatalogReader.read("i18n/absent.tsv") }.exceptionOrNull()?.message)
            .contains("Missing label catalog resource: i18n/absent.tsv")
    }

    @Test
    fun `the loader never assumes a directory`() {
        // The path is data: the same file resolves through any prefix the caller passes.
        assertThat(runCatching { LabelCatalogReader.read("label-catalog-test.tsv") }.exceptionOrNull())
            .isNotNull
    }
}
