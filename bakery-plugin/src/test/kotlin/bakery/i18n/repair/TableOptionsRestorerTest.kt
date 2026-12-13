package bakery.i18n.repair

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-I18N-OUTPUT table follow-up — the deterministic restoration of the table
 * attributes the translator dropped (`options="header"`, lost `cols`).
 *
 * The artifact gate measured 306 variants missing the attribute the model never
 * rewrites. The repair is reference-aware, by table index, and must be a strict
 * no-op on a converged article.
 */
class TableOptionsRestorerTest {
    @Test
    fun `restores options header from the reference table`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom | Valeur\n|===\n"
        val variant = "= Title\n\n|===\n| Name | Value\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.divergent).isFalse()
        assertThat(restored.text).isEqualTo("= Title\n\n[options=\"header\"]\n|===\n| Name | Value\n|===\n")
    }

    @Test
    fun `restores the lost cols together with the header option`() {
        val reference = "= Titre\n\n[cols=\"2,4\", options=\"header\"]\n|===\n| Nom | Valeur\n|===\n"
        val variant = "= Title\n\n|===\n| Name | Value\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.text)
            .isEqualTo("= Title\n\n[cols=\"2,4\", options=\"header\"]\n|===\n| Name | Value\n|===\n")
    }

    @Test
    fun `keeps the variant cols and adds only the missing header option`() {
        val reference = "= Titre\n\n[cols=\"2,4\", options=\"header\"]\n|===\n| Nom | Valeur\n|===\n"
        val variant = "= Title\n\n[cols=\"3,5,10\"]\n|===\n| Name | Value\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.text)
            .isEqualTo("= Title\n\n[cols=\"3,5,10\", options=\"header\"]\n|===\n| Name | Value\n|===\n")
    }

    @Test
    fun `a variant that already carries the option is byte-identical`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom\n|===\n"
        val variant = "= Title\n\n[options=\"header\"]\n|===\n| Name\n|===\n"

        assertThat(TableOptionsRestorer.restore(reference, variant).text).isEqualTo(variant)
    }

    @Test
    fun `a reference without the option never adds one`() {
        val reference = "= Titre\n\n|===\n| Nom\n|===\n"
        val variant = "= Title\n\n|===\n| Name\n|===\n"

        assertThat(TableOptionsRestorer.restore(reference, variant).text).isEqualTo(variant)
    }

    @Test
    fun `a reference using the percent header shorthand is not rewritten`() {
        val reference = "= Titre\n\n[%header,format=csv]\n|===\n| Nom\n|===\n"
        val variant = "= Title\n\n|===\n| Name\n|===\n"

        assertThat(TableOptionsRestorer.restore(reference, variant).text).isEqualTo(variant)
    }

    @Test
    fun `a table inside a listing is never touched`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom\n|===\n"
        val variant =
            "= Title\n\n----\n[options=\"header\"]\n|===\n| Name\n|===\n----\n\n|===\n| Other\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.divergent).isFalse()
        assertThat(restored.text)
            .isEqualTo(
                "= Title\n\n----\n[options=\"header\"]\n|===\n| Name\n|===\n----\n\n[options=\"header\"]\n|===\n| Other\n|===\n",
            )
    }

    @Test
    fun `a table inside a block comment is never touched`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom\n|===\n"
        val variant =
            "= Title\n\n////\n[options=\"header\"]\n|===\n| Name\n|===\n////\n\n|===\n| Other\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.text)
            .isEqualTo(
                "= Title\n\n////\n[options=\"header\"]\n|===\n| Name\n|===\n////\n\n[options=\"header\"]\n|===\n| Other\n|===\n",
            )
    }

    @Test
    fun `a table inside an HTML comment is never touched`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom\n|===\n"
        val variant =
            "= Title\n\n<!--\n[options=\"header\"]\n|===\n| Name\n|===\n-->\n\n|===\n| Other\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.text)
            .isEqualTo(
                "= Title\n\n<!--\n[options=\"header\"]\n|===\n| Name\n|===\n-->\n\n[options=\"header\"]\n|===\n| Other\n|===\n",
            )
    }

    @Test
    fun `a table count mismatch leaves the article untouched and reports divergence`() {
        val reference = "= Titre\n\n[options=\"header\"]\n|===\n| Nom\n|===\n"
        val variant = "= Title\n\n|===\n| One\n|===\n\n|===\n| Two\n|===\n"

        val restored = TableOptionsRestorer.restore(reference, variant)

        assertThat(restored.divergent).isTrue()
        assertThat(restored.text).isEqualTo(variant)
    }

    @Test
    fun `the restoration is idempotent`() {
        val reference = "= Titre\n\n[cols=\"2,4\", options=\"header\"]\n|===\n| Nom | Valeur\n|===\n"
        val variant = "= Title\n\n|===\n| Name | Value\n|===\n"

        val once = TableOptionsRestorer.restore(reference, variant).text
        val twice = TableOptionsRestorer.restore(reference, once)

        assertThat(twice.divergent).isFalse()
        assertThat(twice.text).isEqualTo(once)
    }
}
