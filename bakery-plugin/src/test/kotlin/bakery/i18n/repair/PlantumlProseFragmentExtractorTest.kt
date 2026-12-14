package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the prose surfaces of a PlantUML block.
 *
 * The extractor is the *observation* half of the repair policy: it lists every
 * translatable fragment so a caller (a residue detector, an audit) can decide
 * what is prose. It never classifies and never writes.
 */
class PlantumlProseFragmentExtractorTest {
    @Test
    fun `a blank block yields no fragment`() {
        assertEquals(emptyList(), PlantumlProseFragmentExtractor.of("   \n\t\n"))
    }

    @Test
    fun `quoted labels are fragments`() {
        val text =
            """
            @startuml
            rectangle "Architecture hexagonale" as A
            @enduml
            """.trimIndent()

        assertEquals(listOf("Architecture hexagonale"), PlantumlProseFragmentExtractor.of(text))
    }

    @Test
    fun `directives are fragments`() {
        val text =
            """
            @startuml
            title Gouvernance du workspace
            header Version 2
            footer Interne
            caption Figure 1
            @enduml
            """.trimIndent()

        assertEquals(
            listOf("Gouvernance du workspace", "Version 2", "Interne", "Figure 1"),
            PlantumlProseFragmentExtractor.of(text),
        )
    }

    @Test
    fun `single-line and block notes are fragments`() {
        val text =
            """
            @startuml
            note right: Le moteur reste déterministe
            note left
              Une note
              sur deux lignes
            end note
            @enduml
            """.trimIndent()

        val fragments = PlantumlProseFragmentExtractor.of(text)

        assertTrue(fragments.contains("Le moteur reste déterministe"))
        assertTrue(fragments.contains("Une note\nsur deux lignes"))
    }

    @Test
    fun `sequence messages and activity labels are fragments`() {
        val text =
            """
            @startuml
            Render -> Navigateur: Repaint
            :Charger le corpus;
            @enduml
            """.trimIndent()

        val fragments = PlantumlProseFragmentExtractor.of(text)

        assertTrue(fragments.contains("Repaint"))
        assertTrue(fragments.contains("Charger le corpus"))
    }

    @Test
    fun `state descriptions and use cases are fragments`() {
        val text =
            """
            @startuml
            state Ready: Prêt à publier
            :Développeur: --> (Publier le site)
            (Relire le contenu) --> (Valider)
            @enduml
            """.trimIndent()

        val fragments = PlantumlProseFragmentExtractor.of(text)

        assertTrue(fragments.contains("Prêt à publier"))
        assertTrue(fragments.contains("Développeur"))
        assertTrue(fragments.contains("Publier le site"))
        assertTrue(fragments.contains("Relire le contenu"))
    }

    @Test
    fun `mindmap nodes are fragments`() {
        val text =
            """
            @startmindmap
            * Workspace
            ** Boroughs
            *** Bakery
            @endmindmap
            """.trimIndent()

        assertEquals(
            listOf("Workspace", "Boroughs", "Bakery"),
            PlantumlProseFragmentExtractor.of(text),
        )
    }

    @Test
    fun `legend cells are fragments`() {
        val text =
            """
            @startuml
            legend
            |= Couleur |= Projet |
            | Rouge | Bakery |
            endlegend
            @enduml
            """.trimIndent()

        val fragments = PlantumlProseFragmentExtractor.of(text)

        assertTrue(fragments.contains("Couleur"))
        assertTrue(fragments.contains("Projet"))
        assertTrue(fragments.contains("Rouge"))
        assertTrue(fragments.contains("Bakery"))
    }

    @Test
    fun `fragments are trimmed and deduplicated`() {
        val text =
            """
            @startuml
            rectangle "  Bakery  " as A
            rectangle "Bakery" as B
            @enduml
            """.trimIndent()

        assertEquals(listOf("Bakery"), PlantumlProseFragmentExtractor.of(text))
    }
}
