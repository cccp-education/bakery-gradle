package bakery.i18n.audit

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — detects a reference-language residue in a
 * translated PlantUML block (the store says TRANSLATED, the artifact is still
 * French).
 */
class PlantumlFrenchResidueTest {
    private fun block(vararg lines: String): String =
        buildString {
            appendLine("@startuml")
            lines.forEach { appendLine(it) }
            appendLine("@enduml")
        }

    @Test
    fun `flags an untouched French sequence message`() {
        val source = block("A -> B : Lance le terminal")
        val variant = block("A -> B : Lance le terminal")

        assertTrue(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `flags a partially translated label with a French stopword`() {
        val source = block("A -> B : Lance le terminal")
        val variant = block("A -> B : Start le terminal")

        assertTrue(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `flags a strong French content word`() {
        val source = block("title Tous modèles <128 Go")
        val variant = block("title 128 Go unifié")

        assertTrue(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `flags a French legend residue`() {
        val source = block("legend right", "|= Couleur |= Projet |", "endlegend")
        val variant = block("legend right", "|= Couleur |= Projet |", "endlegend")

        assertTrue(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag a properly translated English block`() {
        val source = block("A -> B : Lance le terminal")
        val variant = block("A -> B : Start the terminal")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag code-only labels`() {
        val source = block("A -> B : getUser()", "class User {", "  - id: integer", "}")
        val variant = block("A -> B : getUser()", "class User {", "  - id: integer", "}")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag a file name containing a French word`() {
        val source = block("A -> B : cat autre_fichier.txt")
        val variant = block("A -> B : cat autre_fichier.txt")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag a path containing projet`() {
        val source = block("A -> B : portfolio/nouveau-projet.adoc")
        val variant = block("A -> B : portfolio/nouveau-projet.adoc")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag the reference language`() {
        val source = block("A -> B : Lance le terminal")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, source, "fr"))
    }

    @Test
    fun `flags a French note left untouched`() {
        val source = block("note right: Le type integer est utilisé")
        val variant = block("note right: Le type integer est utilisé")

        assertTrue(PlantumlFrenchResidue.hasResidue(source, variant, "en"))
    }

    @Test
    fun `does not flag a language-code folder`() {
        val source = block("package \"Sources\" {", "  folder \"en/\" {", "    [article1.adoc]", "  }", "}")
        val variant = block("package \"مصادر\" {", "  folder \"en/\" {", "    [article1.adoc]", "  }", "}")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "ar"))
    }

    @Test
    fun `does not flag a salt tree`() {
        val source = block("@startsalt", "{", "+ projet-jbake", "++ content", "}", "@endsalt")
        val variant = block("@startsalt", "{", "+ projet-jbake", "++ content", "}", "@endsalt")

        assertFalse(PlantumlFrenchResidue.hasResidue(source, variant, "ar"))
    }
}
