package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * CHE-I18N-ARTICLE-LOCALE — removes the LLM meta-comment sentinels the
 * translator left in the body.
 *
 * The historical batches answered some fragments with their own machinery
 * (`(Note: Since no French text was provided…)`, `(no output)`) and the result
 * was frozen as `TRANSLATED`. Re-translating the whole article to remove one
 * sentence is not eligible (Ink Economy Law): the sentinel is a model artifact,
 * not content, and the repair is deterministic.
 *
 * Source-aware: a marker the *reference* legitimately carries is never removed.
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
class LlmSentinelStripperTest {
    private val stripper = LlmSentinelStripper()

    @Test
    fun `strips the no-French-text sentinel`() {
        val text = "Der Aufruf `build.gradle.kts` (Note: Since no French text was provided, there is nothing to translate.) bleibt stabil."

        assertEquals("Der Aufruf `build.gradle.kts` bleibt stabil.", stripper.strip(text, source = "L'appel `build.gradle.kts` reste stable."))
    }

    @Test
    fun `strips a nested parenthesis inside the sentinel`() {
        val text = "Ici (Note: The output preserves the exact characters you provided, including the leading space(s) around the colon.) `192.168.1.1`."

        assertEquals("Ici `192.168.1.1`.", stripper.strip(text, source = "Ici `192.168.1.1`."))
    }

    @Test
    fun `strips the bare no-output sentinel`() {
        assertEquals("Rien à voir.", stripper.strip("Rien (no output) à voir.", source = "Rien à voir."))
        assertEquals("Rien à voir.", stripper.strip("Rien (No output) à voir.", source = "Rien à voir."))
    }

    @Test
    fun `keeps a marker the reference legitimately carries`() {
        val text = "Le programme affiche (no output)."
        val source = "Le programme affiche (no output)."

        assertEquals(text, stripper.strip(text, source))
    }

    @Test
    fun `keeps a genuine editorial note`() {
        val text = "Le résultat (Note: vérifié sur JDK 25) est stable."
        val source = "Le résultat (Note: vérifié sur JDK 25) est stable."

        assertEquals(text, stripper.strip(text, source))
    }

    @Test
    fun `does not leave a double space`() {
        assertEquals("a b", stripper.strip("a (no output) b", source = "a b"))
    }

    @Test
    fun `is byte-identical when there is nothing to strip`() {
        val text = "= Article\n\nProse propre.\n"

        assertEquals(text, stripper.strip(text, source = "= Article\n\nProse propre.\n"))
    }
}
