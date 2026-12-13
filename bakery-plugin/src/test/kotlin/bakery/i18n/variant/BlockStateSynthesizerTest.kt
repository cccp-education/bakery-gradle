package bakery.i18n.variant

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — the synthetic work state pins the diagram
 * blocks to `PENDING` and every other block to `TRANSLATED`, using the pipeline's
 * own parser and hash function.
 */
class BlockStateSynthesizerTest {
    private val article =
        """= Mon article

Un paragraphe de prose.

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI\nOpen Source, frei" as CLI
@enduml
----
"""

    @Test
    fun `the diagram block is PENDING and the prose block is TRANSLATED`() {
        val store = BlockStateSynthesizer.synthesize(article)
        val lines = store.lines().filter { it.isNotBlank() }

        assertTrue(lines.any { it.endsWith(":PENDING") }, "the diagram must be PENDING: $lines")
        assertTrue(lines.any { it.endsWith(":TRANSLATED") }, "the prose must be TRANSLATED: $lines")
    }

    @Test
    fun `synthesis is deterministic`() {
        assertTrue(BlockStateSynthesizer.synthesize(article) == BlockStateSynthesizer.synthesize(article))
    }

    @Test
    fun `an article without a diagram marks nothing PENDING`() {
        val store = BlockStateSynthesizer.synthesize("= Article\n\nJuste de la prose.\n")

        assertFalse(store.contains("PENDING"))
    }
}
