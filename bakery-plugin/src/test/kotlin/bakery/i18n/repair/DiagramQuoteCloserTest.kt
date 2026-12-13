package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CHE-DIAGRAM D2 — the deterministic quote closer.
 *
 * A translation can drop the closing quote of a label (`"83px`); PlantUML then
 * degrades the block. The closer only touches the body of a `[plantuml]` block,
 * closes an open quote at the end of the line, and is idempotent.
 */
class DiagramQuoteCloserTest {
    private fun article(block: String) =
        """= Article

Un paragraphe de prose.

$block
"""

    @Test
    fun `closes a quote dropped on a sequence message`() {
        val doc =
            article(
                """[plantuml, sequence, svg]
----
@startuml
JS -> DOM: heroSection.style.paddingTop = "83px
@enduml
----""",
            )

        val repaired = DiagramQuoteCloser.closeOpenQuotes(doc)

        assertTrue(repaired.contains("heroSection.style.paddingTop = \"83px\""))
    }

    @Test
    fun `closes a quote dropped around an attribute value`() {
        val doc =
            article(
                """[plantuml, state, svg]
----
@startuml
Render -> Render: styles avec data-bs-theme="dark
@enduml
----""",
            )

        val repaired = DiagramQuoteCloser.closeOpenQuotes(doc)

        assertTrue(repaired.contains("data-bs-theme=\"dark\""))
    }

    @Test
    fun `a balanced block is byte-identical`() {
        val doc =
            article(
                """[plantuml, stack, svg]
----
@startuml
rectangle "Valid\nLabel" as A
JS -> DOM: paddingTop = "83px"
@enduml
----""",
            )

        assertEquals(doc, DiagramQuoteCloser.closeOpenQuotes(doc))
    }

    @Test
    fun `an escaped quote is not a delimiter`() {
        val doc =
            article(
                """[plantuml, stack, svg]
----
@startuml
rectangle "a \"quoted\" label" as A
@enduml
----""",
            )

        assertEquals(doc, DiagramQuoteCloser.closeOpenQuotes(doc))
    }

    @Test
    fun `a prose line outside a plantuml block is never touched`() {
        val doc = "= Article\n\nHe said \"hello\n\n[source,kotlin]\n----\nval x = \"a\n----\n"

        assertEquals(doc, DiagramQuoteCloser.closeOpenQuotes(doc))
    }

    @Test
    fun `a dot-delimited diagram is repaired`() {
        val doc =
            article(
                """[plantuml, sequence, svg]
....
@startuml
rectangle "Broken
@enduml
....
""",
            )

        val repaired = DiagramQuoteCloser.closeOpenQuotes(doc)

        assertTrue(repaired.contains("rectangle \"Broken\""))
    }

    @Test
    fun `the repair is idempotent`() {
        val doc =
            article(
                """[plantuml, sequence, svg]
----
@startuml
JS -> DOM: value = "83px
@enduml
----""",
            )

        val once = DiagramQuoteCloser.closeOpenQuotes(doc)

        assertEquals(once, DiagramQuoteCloser.closeOpenQuotes(once))
    }

    @Test
    fun `a dropped quote is closed against a quoted source block`() {
        val source =
            article(
                """[plantuml, sequence, svg]
----
@startuml
JS -> DOM: value = "83px"
@enduml
----""",
            )
        val variant =
            article(
                """[plantuml, sequence, svg]
----
@startuml
JS -> DOM: value = "83px
@enduml
----""",
            )

        val repaired = DiagramQuoteCloser.closeOpenQuotes(source, variant)

        assertTrue(repaired.contains("value = \"83px\""))
    }

    @Test
    fun `a stray quote is removed when the source block has none`() {
        val source =
            article(
                """[plantuml, activity, svg]
----
@startuml
:**Cloud GPU H100 spot** ($1.38–3/h)
+ Unsloth/Modal pour fine-tuning
Performance brute maximale;
@enduml
----""",
            )
        val variant =
            article(
                """[plantuml, activity, svg]
----
@startuml
:Cloud GPU H100 spot" ($1.38–3/h)
+ Unsloth/Modal pour fine-tuning
Performance brute maximale;
@enduml
----""",
            )

        val repaired = DiagramQuoteCloser.closeOpenQuotes(source, variant)

        assertTrue(!repaired.contains("spot\""), "the stray quote must be removed: $repaired")
        assertTrue(repaired.contains("spot ("), repaired)
    }
}
