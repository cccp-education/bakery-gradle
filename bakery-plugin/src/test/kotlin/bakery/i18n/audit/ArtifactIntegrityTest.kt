package bakery.i18n.audit

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-MODELS US-9d-2 — the artifact inspector proves each structural
 * deviation it can observe, and masks the code/comment noise that would
 * otherwise produce false positives.
 */
class ArtifactIntegrityTest {
    private val reference =
        """
        = An article

        toc::[]

        == First section

        Some prose.

        [options="header"]
        |===
        | a | b
        |===

        image::diagram.png[]

        [plantuml, flow]
        ----
        @startuml
        A -> B
        @enduml
        ----
        """.trimIndent()

    @Test
    fun `an identical variant carries no defect`() {
        assertThat(ArtifactIntegrity.inspect(reference, reference, "en")).isEmpty()
    }

    @Test
    fun `a lost toc macro is proven`() {
        val variant = reference.replace("toc::[]", "tik::[]")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.TOC_MACRO_LOST)
    }

    @Test
    fun `a lost table option is proven`() {
        val variant = reference.replace("""options="header"""", "")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.TABLE_OPTIONS_LOST)
    }

    @Test
    fun `a lost image macro is proven`() {
        val variant = reference.replace("image::diagram.png[]", "")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.IMAGE_MACRO_LOST)
    }

    @Test
    fun `a missing section is proven`() {
        val variant = reference.replace("== First section", "")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.SECTION_COUNT_DRIFT)
    }

    @Test
    fun `an example block delimiter is never counted as a heading`() {
        val full =
            """
            = An article

            == Section

            [NOTE]
            ====
            Some note.
            ====

            Some prose.
            """.trimIndent()
        val withoutNote =
            """
            = An article

            == Section

            Some prose.
            """.trimIndent()

        assertThat(ArtifactIntegrity.inspect(full, withoutNote, "en"))
            .doesNotContain(ArtifactDefect.SECTION_COUNT_DRIFT)
    }

    @Test
    fun `a level-4 heading still counts as a section`() {
        val withHeading = "= An article\n\n==== Sub section\n\nBody.\n"
        val withoutHeading = "= An article\n\nBody.\n"

        assertThat(ArtifactIntegrity.inspect(withHeading, withoutHeading, "en"))
            .contains(ArtifactDefect.SECTION_COUNT_DRIFT)
    }

    @Test
    fun `a renamed diagram id is proven`() {
        val variant = reference.replace("plantuml, flow", "plantuml, flux")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.DIAGRAM_ID_DRIFT)
    }

    @Test
    fun `a lost diagram block is proven`() {
        val variant = reference.substringBefore("[plantuml")

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.DIAGRAM_COUNT_DRIFT)
    }

    @Test
    fun `duplicated content is proven`() {
        val variant = reference + reference

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.DUPLICATED_CONTENT)
    }

    @Test
    fun `a refusal is a defect only when the reference does not quote it`() {
        val refusal = "Please provide the French text you would like me to translate."

        assertThat(ArtifactIntegrity.inspect(reference, "$reference\n$refusal", "en"))
            .contains(ArtifactDefect.LANGUAGE_REFUSAL)
        assertThat(ArtifactIntegrity.inspect("$reference\n$refusal", "$reference\n$refusal", "en"))
            .doesNotContain(ArtifactDefect.LANGUAGE_REFUSAL)
    }

    @Test
    fun `a leaked sentinel is proven`() {
        val variant = "$reference\n\nA __PLT12__ placeholder."

        assertThat(ArtifactIntegrity.inspect(reference, variant, "en"))
            .contains(ArtifactDefect.LEAKED_SENTINEL)
    }

    @Test
    fun `a wrong script is proven only on a substantive non-latin article`() {
        val long = reference.repeat(4)

        assertThat(ArtifactIntegrity.inspect(long, long, "ar"))
            .contains(ArtifactDefect.WRONG_SCRIPT)
        assertThat(ArtifactIntegrity.inspect(long, long, "en"))
            .doesNotContain(ArtifactDefect.WRONG_SCRIPT)
        assertThat(ArtifactIntegrity.inspect("= Tiny", "= Tiny", "ar"))
            .doesNotContain(ArtifactDefect.WRONG_SCRIPT)
    }

    @Test
    fun `a fenced example is never read as a macro`() {
        val fenced = "$reference\n\n----\ntoc::[]\n----"

        assertThat(ArtifactIntegrity.inspect(fenced, fenced, "en")).isEmpty()
    }

    @Test
    fun `a commented-out macro is never read as a lost macro`() {
        val commented = reference.replace("image::diagram.png[]", "// image::diagram.png[]")
        val variant = reference.replace("image::diagram.png[]", "")

        assertThat(ArtifactIntegrity.inspect(commented, variant, "en"))
            .doesNotContain(ArtifactDefect.IMAGE_MACRO_LOST)
    }
}
