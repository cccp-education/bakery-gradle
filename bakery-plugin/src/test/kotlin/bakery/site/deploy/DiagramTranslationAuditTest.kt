package bakery.site.deploy

import bakery.i18n.variant.VariantLayout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * SS-7-7 — the diagram-leaf measurement surfaces French-residue and structurally
 * divergent variant diagrams for the translation tree.
 */
class DiagramTranslationAuditTest {
    @field:TempDir
    lateinit var project: File

    private fun article(
        label: String,
        includeDiagram: Boolean = true,
    ): String =
        buildString {
            appendLine("= Demo")
            appendLine()
            if (includeDiagram) {
                appendLine("[plantuml, demo, svg]")
                appendLine("----")
                appendLine("@startuml")
                appendLine("A -> B : $label")
                appendLine("@enduml")
                appendLine("----")
            }
        }

    private fun corpus(
        variantLabel: String,
        variantDiagram: Boolean = true,
    ) {
        val reference = project.resolve("jbake/content/blog")
        val variant = project.resolve("jbake/i18n/en/content/blog")
        reference.mkdirs()
        variant.mkdirs()
        reference.resolve("demo.adoc").writeText(article("Lance le terminal"))
        variant.resolve("demo.adoc").writeText(article(variantLabel, variantDiagram))
    }

    private fun audit() =
        DiagramTranslationAudit.violations(
            layout = VariantLayout(project.resolve("jbake")),
            languages = listOf("fr", "en"),
            referenceLanguage = "fr",
        )

    @Test
    fun `a French-residue diagram is reported as untranslated`() {
        corpus(variantLabel = "Lance le terminal")

        val violation = audit().single()
        assertEquals(DiagramTranslationAudit.DIAGRAM_UNTRANSLATED, violation.kind)
        assertTrue(violation.detail.startsWith("en/blog/demo.adoc"))
    }

    @Test
    fun `a translated diagram is not reported`() {
        corpus(variantLabel = "Start the terminal")

        assertTrue(audit().isEmpty())
    }

    @Test
    fun `a structurally divergent variant is reported`() {
        corpus(variantLabel = "Lance le terminal", variantDiagram = false)

        val violation = audit().single()
        assertEquals(DiagramTranslationAudit.DIAGRAM_STRUCTURAL_DIVERGENCE, violation.kind)
        assertEquals("en/blog/demo.adoc", violation.detail)
    }
}
