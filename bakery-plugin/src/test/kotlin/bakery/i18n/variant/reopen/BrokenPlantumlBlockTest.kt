package bakery.i18n.variant.reopen

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CHE-DIAGRAM D2 — the broken-label detector.
 *
 * A valid translated `[plantuml]` block keeps the newline as the escape `\n`; a
 * broken one carries a real line break inside a quoted label (PlantUML
 * `Syntax Error?`, block degraded to a literal listing). The detector is scoped to
 * the block body: a raw newline in prose is never reported.
 */
class BrokenPlantumlBlockTest {
    private fun article(block: String) =
        """= Article

Un paragraphe de prose.

$block
"""

    @Test
    fun `an escaped newline inside a label is not broken`() {
        val doc =
            article(
                """[plantuml,stack,svg]
----
@startuml
rectangle "vibe coding CLI\nOpen source, free" as CLI
@enduml
----""",
            )

        assertFalse(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `an escaped quote does not change the delimiter parity`() {
        val doc =
            article(
                """[plantuml,stack,svg]
----
@startuml
rectangle "a \"quoted\" label" as A
@enduml
----""",
            )

        assertFalse(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `a real newline inside a label is broken`() {
        val doc =
            article(
                """[plantuml,stack,svg]
----
@startuml
rectangle "vibe coding CLI
Open source, free" as CLI
@enduml
----""",
            )

        assertTrue(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `a raw newline outside any plantuml block is never reported`() {
        val doc =
            """= Article

[source,kotlin]
----
val greeting = "hello
world"
----
"""

        assertFalse(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `an article without any plantuml block is not broken`() {
        assertFalse(BrokenPlantumlBlock.hasBrokenLabel("= Article\n\nJust prose.\n"))
    }

    @Test
    fun `only the broken block of a multi-block article is flagged`() {
        val doc =
            article(
                """[plantuml,first,svg]
----
@startuml
rectangle "Valid\nLabel" as A
@enduml
----

[plantuml,second,svg]
----
@startuml
rectangle "Broken
Label" as B
@enduml
----""",
            )

        assertTrue(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `a header without a comma is recognised`() {
        val doc =
            article(
                """[plantuml]
----
@startuml
class "Broken
Label"
@enduml
----""",
            )

        assertTrue(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `a dot-delimited diagram is never confused with a later listing`() {
        val doc =
            article(
                """[plantuml, sequence-diagram, svg]
....
@startuml
rectangle "Valid\nLabel" as A
@enduml
....
""",
            ) +
                """

                [source,html]
                ----
                <span style="display:inline-block;
                             width:1em;
                             height:1em">
                </span>
                ----
                """

        assertFalse(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }

    @Test
    fun `a real newline inside a dot-delimited label is broken`() {
        val doc =
            article(
                """[plantuml, sequence-diagram, svg]
....
@startuml
rectangle "Broken
Label" as A
@enduml
....
""",
            )

        assertTrue(BrokenPlantumlBlock.hasBrokenLabel(doc))
    }
}
