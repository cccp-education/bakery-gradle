package bakery.i18n.variant

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — locating the `[plantuml]` block index.
 *
 * The block-checksum work state is keyed by the block index in the pivot block
 * list. The surgical eviction relies on this locator matching the pipeline's own
 * segmentation (same `education.cccp.document.translation.AsciiDocParser`).
 */
class PlantumlBlockLocatorTest {
    @Test
    fun `a plantuml block as the first body block is index zero`() {
        val doc =
            """= Article

[plantuml,stack,svg]
----
@startuml
rectangle "A" as A
@enduml
----
"""

        assertEquals(setOf(0), PlantumlBlockLocator.indicesIn(doc))
    }

    @Test
    fun `a plantuml block after a heading and a paragraph is the third block`() {
        val doc =
            """= Article

== Section

Un paragraphe.

[plantuml,stack,svg]
----
@startuml
rectangle "A" as A
@enduml
----
"""

        assertEquals(setOf(2), PlantumlBlockLocator.indicesIn(doc))
    }

    @Test
    fun `two plantuml blocks are both located`() {
        val doc =
            """= Article

[plantuml,one,svg]
----
@startuml
rectangle "A" as A
@enduml
----

[plantuml,two,svg]
----
@startuml
rectangle "B" as B
@enduml
----
"""

        assertEquals(setOf(0, 1), PlantumlBlockLocator.indicesIn(doc))
    }

    @Test
    fun `an article without a plantuml block has no index`() {
        assertEquals(emptySet(), PlantumlBlockLocator.indicesIn("= Article\n\nJust prose.\n"))
    }
}
