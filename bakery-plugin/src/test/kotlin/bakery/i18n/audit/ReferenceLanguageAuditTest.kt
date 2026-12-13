package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the reference tree must not ship foreign interface
 * labels; the residue list is site data.
 */
class ReferenceLanguageAuditTest {
    private fun reference(
        root: File,
        content: String,
    ): VariantLayout {
        val bake = root.resolve("jbake")
        bake.resolve("templates").mkdirs()
        bake.resolve("templates/menu.thyme").writeText(content)
        return VariantLayout(bake)
    }

    @Test
    fun `a visible run and an attribute value are both reported`(
        @TempDir root: File,
    ) {
        val layout =
            reference(
                root,
                """
                <button aria-label="Close">Close</button>
                <span>Accueil</span>
                """.trimIndent(),
            )

        val violations = ReferenceLanguageAudit.audit(layout, labels = setOf("Close"))

        assertThat(violations.map { it.kind }).containsOnly(ReferenceLanguageAudit.FOREIGN_LABEL)
        assertThat(violations.map { it.detail }).containsOnly("templates/menu.thyme → Close")
    }

    @Test
    fun `a run outside the curated list is never flagged`(
        @TempDir root: File,
    ) {
        val layout = reference(root, "<span>Linux</span>")

        assertThat(ReferenceLanguageAudit.audit(layout, labels = setOf("Close"))).isEmpty()
    }

    @Test
    fun `no declared labels measures nothing`(
        @TempDir root: File,
    ) {
        val layout = reference(root, "<span>Close</span>")

        assertThat(ReferenceLanguageAudit.audit(layout)).isEmpty()
    }
}
