package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the corrupted-translation detector.
 *
 * A translation corrupted by the injected reference document (reference
 * sections pasted inside translated paragraphs) or by model sentinels
 * (`(No output)`, `(No text to translate)`) was frozen by the block checksums.
 * The detector compares a target against its source and only flags markers the
 * source does not legitimately carry.
 */
class CorruptedTranslationDetectorTest {
    @Test
    fun `a reference section pasted into a paragraph is corruption`() {
        val source = "._Public cible :_\nDéveloppeurs Kotlin de niveau intermédiaire à avancé."
        val target =
            "._Zielgruppe :_ ### Gradle Integration JBake can be integrated into Gradle builds " +
                "using the JBake Gradle plugin."

        assertTrue(CorruptedTranslationDetector.isCorrupted(source, target))
    }

    @Test
    fun `an llm sentinel in the target is corruption`() {
        val source = "(https://fr.wikipedia.org/wiki/Interface_en_ligne_de_commande[CLI]) postgresql,"
        val target = "(No output)https://fr.wikipedia.org/wiki/Interface_en_ligne_de_commande[postgresql,"

        assertTrue(CorruptedTranslationDetector.isCorrupted(source, target))
    }

    @Test
    fun `a target marker that the source also carries is not corruption`() {
        val source = "Voir la section ### Gradle Integration de la documentation JBake."
        val target = "See the ### Gradle Integration section of the JBake documentation."

        assertFalse(CorruptedTranslationDetector.isCorrupted(source, target))
    }

    @Test
    fun `a genuine translation is not corruption`() {
        val source = "Bonjour le monde"
        val target = "Hallo Welt"

        assertFalse(CorruptedTranslationDetector.isCorrupted(source, target))
    }

    @Test
    fun `a source with frontmatter sentinels does not flag a clean target`() {
        val source = "= Article\n:jbake-type: post\n\nContenu propre."
        val target = "= Artikel\n:jbake-type: post\n\nSauberer Inhalt."

        assertFalse(CorruptedTranslationDetector.isCorrupted(source, target))
    }

    @Test
    fun `the detector reports every corrupted path of a corpus`() {
        val sources =
            mapOf(
                "a.adoc" to "Texte propre.",
                "b.adoc" to "._Public cible :_\nDéveloppeurs Kotlin.",
            )
        val targets =
            mapOf(
                "a.adoc" to "Sauberer Text.",
                "b.adoc" to "._Zielgruppe :_ ### Gradle Integration JBake can be integrated.",
            )

        assertEquals(listOf("b.adoc"), CorruptedTranslationDetector.corruptedPaths(sources, targets))
    }

    @Test
    fun `the detector ignores paths absent from the targets`() {
        val sources = mapOf("a.adoc" to "Texte propre.", "missing.adoc" to "Autre texte.")
        val targets = mapOf("a.adoc" to "Sauberer Text.")

        assertEquals(emptyList(), CorruptedTranslationDetector.corruptedPaths(sources, targets))
    }
}
