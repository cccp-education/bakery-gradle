package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the deterministic label joiner.
 *
 * PlantUML requires the escape `\n` inside a quoted label; a translation that
 * returns a raw newline makes the block fail and asciidoctor-diagram degrades it
 * to a literal listing (the diagram disappears). Joining the wrapped lines back
 * into one label with the `\n` escape is deterministic: zero metered call.
 */
class PlantumlLabelJoinerTest {
    @Test
    fun `joins a label broken over two lines`() {
        val article =
            "[plantuml, format=svg]\n----\n@startuml\nrectangle \"AGENT.adoc\n(Wurzel — EAGER)\" as AGENT\n@enduml\n----\n"

        val repaired = PlantumlLabelJoiner.join(article)

        assertEquals(
            "[plantuml, format=svg]\n----\n@startuml\nrectangle \"AGENT.adoc\\n(Wurzel — EAGER)\" as AGENT\n@enduml\n----\n",
            repaired,
        )
    }

    @Test
    fun `joins a label broken over three lines`() {
        val article =
            "[plantuml]\n----\n@startuml\nrectangle \"🏗️ Architektur\nDetaillierter\nBacklog US\" as ARCHI\n@enduml\n----\n"

        val repaired = PlantumlLabelJoiner.join(article)

        assertEquals(
            "[plantuml]\n----\n@startuml\nrectangle \"🏗️ Architektur\\nDetaillierter\\nBacklog US\" as ARCHI\n@enduml\n----\n",
            repaired,
        )
    }

    @Test
    fun `a valid diagram is byte-identical`() {
        val article = "[plantuml]\n----\n@startuml\nrectangle \"Migration\\nAsciiDoc\" as A\n@enduml\n----\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `prose outside a plantuml block is never touched`() {
        val article = "= Article\n\nUn paragraphe \"cité\nsur deux lignes\".\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `a non plantuml listing is never touched`() {
        val article = "[source,kotlin]\n----\nval s = \"une chaîne\nsur deux lignes\"\n----\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `never merges past the block fence when a quote stays open`() {
        val article =
            "[plantuml]\n----\n@startuml\nnote right\n  \"guillemet jamais fermé\nend note\n@enduml\n----\n\nProse intacte.\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `joins a label in a dot-delimited block`() {
        val article = "[plantuml, sequence-diagram, svg]\n....\n@startuml\nrectangle \"A\nB\" as X\n@enduml\n....\n"

        assertEquals(
            "[plantuml, sequence-diagram, svg]\n....\n@startuml\nrectangle \"A\\nB\" as X\n@enduml\n....\n",
            PlantumlLabelJoiner.join(article),
        )
    }

    @Test
    fun `joins an unquoted note label broken over two lines`() {
        val article =
            "[plantuml]\n----\n@startuml\nstart\n    note right: New developers\nrely on it... and make mistakes\nstop\n@enduml\n----\n"

        assertEquals(
            "[plantuml]\n----\n@startuml\nstart\n    note right: New developers\\nrely on it... and make mistakes\nstop\n@enduml\n----\n",
            PlantumlLabelJoiner.join(article),
        )
    }

    @Test
    fun `joins an unquoted note label broken over three lines`() {
        val article =
            "[plantuml]\n----\n@startuml\nnote right of proc : Proceso congelado\nen memoria\nsin salida\nend note\n@enduml\n----\n"

        assertEquals(
            "[plantuml]\n----\n@startuml\nnote right of proc : Proceso congelado\\nen memoria\\nsin salida\nend note\n@enduml\n----\n",
            PlantumlLabelJoiner.join(article),
        )
    }

    @Test
    fun `joins a note continuation that starts with a bullet marker`() {
        val article =
            "[plantuml]\n----\n@startuml\n:graphify-out/graph.json;\nnote right: Nodes + edges\n+ communities\n@enduml\n----\n"

        assertEquals(
            "[plantuml]\n----\n@startuml\n:graphify-out/graph.json;\nnote right: Nodes + edges\\n+ communities\n@enduml\n----\n",
            PlantumlLabelJoiner.join(article),
        )
    }

    @Test
    fun `a valid note followed by a sequence statement is byte-identical`() {
        val article =
            "[plantuml]\n----\n@startuml\nnote right: Thème sombre\nRender -> Navigateur: Repaint\n@enduml\n----\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `a multi-line note block is byte-identical`() {
        val article =
            "[plantuml]\n----\n@startuml\nnote right\n  first line\n  second line\nend note\n@enduml\n----\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }

    @Test
    fun `a note with an explicit newline escape is byte-identical`() {
        val article =
            "[plantuml]\n----\n@startuml\nnote right: Already\\nescaped\n@enduml\n----\n"

        assertEquals(article, PlantumlLabelJoiner.join(article))
    }
}
