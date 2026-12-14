package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the deterministic repair of the variant
 * article frontmatter.
 *
 * The block translator rewrites the editorial metadata but two structural keys
 * escape it (`:toc-title:`, `:jbake-lang:`), and an interrupted translation can
 * lose the RTL direction. The labels are the site's data, injected as a lookup;
 * repairing them costs zero metered call (Ink Economy Law).
 */
class VariantFrontMatterRepairerTest {
    private val labels = mapOf("fr" to "Table des matières", "en" to "Table of Contents", "de" to "Inhaltsverzeichnis")

    private val repairer = VariantFrontMatterRepairer { language -> labels.getValue(language) }

    @Test
    fun `localises the reference toc title`() {
        val input = "= Artikel\n:jbake-lang: de\n:toc-title: Table des matières\n:jbake-type: post\n\nProsa.\n"

        val output = repairer.localizeTocTitle(input, "de")

        assertEquals("= Artikel\n:jbake-lang: de\n:toc-title: Inhaltsverzeichnis\n:jbake-type: post\n\nProsa.\n", output)
    }

    @Test
    fun `localises the Sommaire variant too`() {
        val input = "= Article\n:toc-title: Sommaire\n\nText.\n"

        val output = repairer.localizeTocTitle(input, "en")

        assertEquals("= Article\n:toc-title: Table of Contents\n\nText.\n", output)
    }

    @Test
    fun `is idempotent and byte-identical when the title is already native`() {
        val input = "= Article\n:toc-title: Inhaltsverzeichnis\n\nText.\n"
        val once = repairer.localizeTocTitle("= A\n:toc-title: Sommaire\n", "de")

        assertEquals(input, repairer.localizeTocTitle(input, "de"))
        assertEquals("= A\n:toc-title: Inhaltsverzeichnis\n", once)
        assertEquals(once, repairer.localizeTocTitle(once, "de"))
    }

    @Test
    fun `leaves an article without toc title byte-identical`() {
        val input = "= Article\n\nText.\n"

        assertEquals(input, repairer.localizeTocTitle(input, "de"))
    }

    @Test
    fun `normalises a reference language code on the variant`() {
        val input = "= Artikel\n:jbake-lang: fr\n:jbake-type: post\n\nText.\n"

        val output = repairer.normalizeJbakeLang(input, "de")

        assertEquals("= Artikel\n:jbake-lang: de\n:jbake-type: post\n\nText.\n", output)
    }

    @Test
    fun `a correct language code is preserved byte-identically`() {
        val input = "= Article\n:jbake-lang: en\n\nText.\n"

        assertEquals(input, repairer.normalizeJbakeLang(input, "en"))
    }

    @Test
    fun `a missing language attribute is restored before imagesdir`() {
        val input = "= Article\n:imagesdir: ./images\n\nText.\n"

        assertEquals(
            "= Article\n:jbake-lang: de\n:imagesdir: ./images\n\nText.\n",
            repairer.normalizeJbakeLang(input, "de"),
        )
    }

    @Test
    fun `an RTL language gets the rtl direction when it is missing`() {
        val input = "= Article\n:jbake-lang: ur\n:imagesdir: ./images\n\nText.\n"

        assertEquals(
            "= Article\n:jbake-lang: ur\n:lang: rtl\n:imagesdir: ./images\n\nText.\n",
            repairer.normalizeDirection(input, "ur"),
        )
    }

    @Test
    fun `an LTR language drops a stale rtl direction`() {
        val input = "= Article\n:jbake-lang: de\n:lang: rtl\n:imagesdir: ./images\n\nText.\n"

        assertEquals(
            "= Article\n:jbake-lang: de\n:imagesdir: ./images\n\nText.\n",
            repairer.normalizeDirection(input, "de"),
        )
    }

    @Test
    fun `the direction repair is idempotent`() {
        val input = "= Article\n:jbake-lang: ur\n:imagesdir: ./images\n\nText.\n"
        val once = repairer.normalizeDirection(input, "ur")

        assertEquals(once, repairer.normalizeDirection(once, "ur"))
    }

    @Test
    fun `restores the title of a page emptied by translation`() {
        val input = "= \n@author\n2025-08-31\n:jbake-type: blog\n:jbake-lang: ar\n:lang: rtl"

        val output = repairer.ensurePageTitle(input, "مدونة")

        assertEquals("= مدونة\n@author\n2025-08-31\n:jbake-type: blog\n:jbake-lang: ar\n:lang: rtl", output)
    }

    @Test
    fun `never invents the title of an article left empty`() {
        val input = "= \n:jbake-type: post\n:jbake-lang: ur\n:lang: rtl\n"

        assertEquals(input, repairer.ensurePageTitle(input, "Blog"))
    }

    @Test
    fun `leaves a non-empty page title byte-identical`() {
        val input = "= 블로그\n:jbake-type: blog\n"

        assertEquals(input, repairer.ensurePageTitle(input, "Blog"))
    }

    @Test
    fun `refuses to repair a page without a template title`() {
        val input = "= \n:jbake-type: blog\n"

        assertEquals(input, repairer.ensurePageTitle(input, null))
        assertEquals(input, repairer.ensurePageTitle(input, "   "))
    }

    @Test
    fun `the page title repair is idempotent`() {
        val input = "= \n:jbake-type: blog\n"
        val once = repairer.ensurePageTitle(input, "مدونة")

        assertEquals(once, repairer.ensurePageTitle(once, "مدونة"))
    }

    @Test
    fun `detects a page whose title is empty but not a post`() {
        assertEquals(true, repairer.isPageWithEmptyTitle("= \n:jbake-type: blog\n"))
        assertEquals(true, repairer.isPageWithEmptyTitle("=\n:jbake-type: page\n"))
        assertEquals(false, repairer.isPageWithEmptyTitle("= \n:jbake-type: post\n"))
        assertEquals(false, repairer.isPageWithEmptyTitle("= Blog\n:jbake-type: blog\n"))
    }
}
