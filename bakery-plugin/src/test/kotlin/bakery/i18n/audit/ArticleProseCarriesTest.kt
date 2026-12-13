package bakery.i18n.audit

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * CHE-I18N-QUALITY — the variant search must be *whitespace-insensitive*.
 *
 * A reference paragraph is the maximal run of prose lines joined by a space, so
 * a hard-break continuation (`… texte, +` / `avec les 256 …`) is one paragraph.
 * The variant may keep the same text on separate lines: a byte search for the
 * joined paragraph then misses it and the "still French" article is never
 * reported — neither by the deployment contract nor by the frozen-prose
 * reopener (dogfooding: `vi/blog/2019/0003` stayed French while the reopener
 * reported 84 other articles).
 */
class ArticleProseCarriesTest {

    @Test
    fun `a wrapped reference paragraph is found in a line-broken variant`() {
        val reference = "= Article\n\nVoici un bout de code, +\navEC les caractères du tableau ASCII +\n\n[source,groovy]\n----\nx\n----\n"
        val variant = "= Artikel\n\nVoici un bout de code, +\navEC les caractères du tableau ASCII +\n\n[source,groovy]\n----\nx\n----\n"

        val carried = ArticleProseExtractor.carriedParagraphs(reference, variant)

        assertEquals(1, carried.size, "the wrapped French paragraph must be reported: $carried")
    }

    @Test
    fun `a genuinely translated paragraph is not reported`() {
        val reference = "= Article\n\nVoici un bout de code, +\navEC les caractères du tableau ASCII +\n"
        val variant = "= Artikel\n\nHier ist ein Codeabschnitt, +\nmit den Zeichen der ASCII-Tabelle +\n"

        assertEquals(emptyList(), ArticleProseExtractor.carriedParagraphs(reference, variant))
    }

    @Test
    fun `single-line paragraphs still match`() {
        val reference = "= Article\n\nBonjour le monde, ceci est un texte.\n"
        val variant = "= Artikel\n\nBonjour le monde, ceci est un texte.\n"

        assertEquals(1, ArticleProseExtractor.carriedParagraphs(reference, variant).size)
    }
}
