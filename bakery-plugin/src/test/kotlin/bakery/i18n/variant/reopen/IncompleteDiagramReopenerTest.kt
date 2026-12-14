package bakery.i18n.variant.reopen

import bakery.i18n.variant.VariantLayout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CHE-I18N-TREE / PLT-TERM-PROTECTION — the incomplete-diagram reopener rewrites the
 * block store with only the French-residue diagram indices PENDING.
 */
class IncompleteDiagramReopenerTest {
    @field:TempDir
    lateinit var project: File

    private fun source(
        label: String,
        includeDiagram: Boolean = true,
    ): String =
        buildString {
            appendLine("= Demo")
            appendLine()
            appendLine("Some prose.")
            appendLine()
            if (includeDiagram) {
                appendLine("[plantuml, demo, svg]")
                appendLine("----")
                appendLine("@startuml")
                appendLine("A -> B : $label")
                appendLine("@enduml")
                appendLine("----")
                appendLine()
            }
        }

    private fun writeCorpus(
        sourceLabel: String,
        variantLabel: String,
        sourceDiagram: Boolean = true,
        variantDiagram: Boolean = true,
    ) {
        val reference = project.resolve("jbake/content/blog")
        val variant = project.resolve("jbake/i18n/en/content/blog")
        reference.mkdirs()
        variant.mkdirs()
        reference.resolve("demo.adoc").writeText(source(sourceLabel, sourceDiagram))
        variant.resolve("demo.adoc").writeText(source(variantLabel, variantDiagram))
    }

    @Test
    fun `flags an article whose diagram prose is still French`() {
        writeCorpus("Lance le terminal", "Lance le terminal")

        val detailed = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scanDetailed("en")

        assertEquals(setOf("blog/demo.adoc"), detailed.keys)
        assertTrue(detailed.getValue("blog/demo.adoc").isNotEmpty())
    }

    @Test
    fun `does not flag a properly translated article`() {
        writeCorpus("Lance le terminal", "Start the terminal")

        assertTrue(IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scanDetailed("en").isEmpty())
    }

    @Test
    fun `reopen writes only the diagram block PENDING`() {
        writeCorpus("Lance le terminal", "Lance le terminal")

        val reopened = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).reopen("en")

        assertEquals(listOf("blog/demo.adoc"), reopened)
        val store =
            project.resolve(
                "jbake/i18n/en/.bakery-block-checksums/content/blog/demo.adoc.checksums",
            )
        assertTrue(store.isFile)
        val lines = store.readLines()
        assertEquals(1, lines.count { it.endsWith(":PENDING") }, lines.toString())
        assertTrue(lines.any { it.endsWith(":TRANSLATED") }, lines.toString())
    }

    @Test
    fun `neutralizeDivergent writes every block TRANSLATED, never PENDING`() {
        writeCorpus("Lance le terminal", "Lance le terminal", sourceDiagram = true, variantDiagram = false)

        val neutralized = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).neutralizeDivergent("en")

        assertEquals(listOf("blog/demo.adoc"), neutralized)
        val store =
            project.resolve(
                "jbake/i18n/en/.bakery-block-checksums/content/blog/demo.adoc.checksums",
            )
        assertTrue(store.isFile)
        val lines = store.readLines()
        assertTrue(lines.isNotEmpty(), lines.toString())
        assertEquals(0, lines.count { it.endsWith(":PENDING") }, lines.toString())
        assertTrue(lines.all { it.endsWith(":TRANSLATED") }, lines.toString())
    }

    @Test
    fun `a structurally divergent variant is reported, never reopened`() {
        writeCorpus("Lance le terminal", "Lance le terminal", sourceDiagram = true, variantDiagram = false)

        val scan = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scan("en")

        assertEquals(listOf("blog/demo.adoc"), scan.divergent)
        assertTrue(scan.incomplete.isEmpty())
    }

    @Test
    fun `an extra variant block is reported as divergent`() {
        writeCorpus("Lance le terminal", "Lance le terminal")
        val variant = project.resolve("jbake/i18n/en/content/blog/demo.adoc")
        variant.writeText(variant.readText() + "\nUn paragraphe en trop.\n")

        val scan = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scan("en")

        assertEquals(listOf("blog/demo.adoc"), scan.divergent)
        assertTrue(scan.incomplete.isEmpty())
    }

    @Test
    fun `a same-count variant with a different block structure is divergent`() {
        val reference = project.resolve("jbake/content/blog").also { it.mkdirs() }
        val variant = project.resolve("jbake/i18n/en/content/blog").also { it.mkdirs() }
        reference.resolve("demo.adoc").writeText(
            "= Demo\n\nSome prose.\n\n[plantuml, demo, svg]\n----\n@startuml\nA -> B : Lance le terminal\n@enduml\n----\n",
        )
        variant.resolve("demo.adoc").writeText(
            "= Demo\n\n[plantuml, demo, svg]\n----\n@startuml\nA -> B : Lance le terminal\n@enduml\n----\n\nSome prose.\n",
        )

        val scan = IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scan("en")

        assertEquals(listOf("blog/demo.adoc"), scan.divergent, "same count, different kinds must be divergent")
        assertTrue(scan.incomplete.isEmpty())
    }

    @Test
    fun `an article without a source diagram is ignored`() {
        writeCorpus("Lance le terminal", "Lance le terminal", sourceDiagram = false, variantDiagram = false)

        assertTrue(IncompleteDiagramReopener(VariantLayout(project.resolve("jbake"))).scanDetailed("en").isEmpty())
    }
}
