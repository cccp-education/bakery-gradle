package bakery.i18n.repair

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-DIAGRAM D2 (S-083) — the reference-aware cleaning of the mistranslated
 * table-of-contents lines. The stray `term:: []` line parses as a description
 * list and shifts every following block index; the delta then duplicates the
 * diagram blocks. The cleaner must remove the stray line and never touch a code
 * block.
 */
class TocMacroCleanerTest {
    private val reference = "= Titre\n\ntoc::[]\n\n== Un\n\nTexte.\n"

    @Test
    fun `a mistranslated toc line is removed and the real macro is kept`() {
        val variant = "= Title\n\nٹوک:: []\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean(reference, variant))
            .isEqualTo("= Title\n\n\ntoc::[]\n\n== One\n")
    }

    @Test
    fun `a mistranslated toc line carrying a model sentinel is removed`() {
        val variant = "= Title\n\nٹک:: [No content to translate]\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean(reference, variant))
            .isEqualTo("= Title\n\n\ntoc::[]\n\n== One\n")
    }

    @Test
    fun `a mistranslated toc line carrying a parenthesized sentinel is removed`() {
        val variant = "= Title\n\nটিক:: (empty)\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean(reference, variant))
            .isEqualTo("= Title\n\n\ntoc::[]\n\n== One\n")
    }

    @Test
    fun `a mistranslated toc line carrying a refusal or a model tag is removed`() {
        val refusal = "= Title\n\nก๊อก:: Please provide the French text you'd like me to translate into Thai.\n\ntoc::[]\n"
        val tag = "= Title\n\n抽动::</think>\n\ntoc::[]\n"

        assertThat(TocMacroCleaner.clean(reference, refusal)).isEqualTo("= Title\n\n\ntoc::[]\n")
        assertThat(TocMacroCleaner.clean(reference, tag)).isEqualTo("= Title\n\n\ntoc::[]\n")
    }

    @Test
    fun `a spaced macro is normalized to the canonical form`() {
        val variant = "= Title\n\ntoc:: []\n\n== One\n"

        assertThat(TocMacroCleaner.clean(reference, variant))
            .isEqualTo("= Title\n\ntoc::[]\n\n== One\n")
    }

    @Test
    fun `a duplicate canonical macro is collapsed to one`() {
        val variant = "= Title\n\ntoc::[]\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean(reference, variant))
            .isEqualTo("= Title\n\ntoc::[]\n\n\n== One\n")
    }

    @Test
    fun `no macro is kept when the reference carries none`() {
        val variant = "= Title\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean("= Titre\n\n== Un\n", variant))
            .isEqualTo("= Title\n\n\n== One\n")
    }

    @Test
    fun `a code block that shows the macro is never touched`() {
        val variant =
            """
            = Title

            [source,asciidoc]
            ----
            tick:: []
            toc::[]
            ----

            == One
            """.trimIndent()

        assertThat(TocMacroCleaner.clean(reference, variant)).isEqualTo(variant)
    }

    @Test
    fun `a genuine description list carried by the reference is preserved`() {
        val source = "= Titre\n\nTerme:: []\n\ntoc::[]\n\n== Un\n"
        val variant = "= Title\n\nTerme:: []\n\ntoc::[]\n\n== One\n"

        assertThat(TocMacroCleaner.clean(source, variant)).isEqualTo(variant)
    }

    @Test
    fun `the cleaning is idempotent`() {
        val variant = "= Title\n\nٹوک:: []\n\ntoc:: []\n\n== One\n"

        val once = TocMacroCleaner.clean(reference, variant)

        assertThat(TocMacroCleaner.clean(reference, once)).isEqualTo(once)
    }
}
