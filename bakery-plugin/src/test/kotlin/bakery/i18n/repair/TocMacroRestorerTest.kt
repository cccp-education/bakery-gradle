package bakery.i18n.repair

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-I18N-OUTPUT P0.3 (S-081) — the `toc::[]` restoration.
 *
 * The gate measured 378 variants missing the macro the model dropped; the repair
 * is deterministic and must never touch a variant that already carries it.
 */
class TocMacroRestorerTest {
    @Test
    fun `the macro is restored before the first section`() {
        val reference = "= Titre\n\ntoc::[]\n\n== Un\n\nTexte.\n"
        val variant = "= Title\n\nIntro.\n\n== One\n\nText.\n"

        assertThat(TocMacroRestorer.restore(reference, variant))
            .isEqualTo("= Title\n\nIntro.\n\ntoc::[]\n\n== One\n\nText.\n")
    }

    @Test
    fun `a variant that already carries the macro is unchanged`() {
        val reference = "= Titre\n\ntoc::[]\n\n== Un\n"
        val variant = "= Title\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroRestorer.restore(reference, variant)).isEqualTo(variant)
    }

    @Test
    fun `a reference without the macro never adds one`() {
        val reference = "= Titre\n\n== Un\n"
        val variant = "= Title\n\n== One\n"

        assertThat(TocMacroRestorer.restore(reference, variant)).isEqualTo(variant)
    }

    @Test
    fun `a variant without a section gets the macro appended`() {
        val reference = "= Titre\n\ntoc::[]\n"
        val variant = "= Title\n\nIntro.\n"

        assertThat(TocMacroRestorer.restore(reference, variant))
            .isEqualTo("= Title\n\nIntro.\n\ntoc::[]")
    }

    @Test
    fun `the restoration is idempotent`() {
        val reference = "= Titre\n\ntoc::[]\n\n== Un\n"
        val variant = "= Title\n\n== One\n"

        val once = TocMacroRestorer.restore(reference, variant)

        assertThat(TocMacroRestorer.restore(reference, once)).isEqualTo(once)
    }

    @Test
    fun `the macro inside a code listing is not the article macro`() {
        val reference = "= Titre\n\ntoc::[]\n\n== Un\n"
        val variant = "= Title\n\n----\ntoc::[]\n----\n\n== One\n"

        assertThat(TocMacroRestorer.restore(reference, variant)).isEqualTo(variant)
    }
}
