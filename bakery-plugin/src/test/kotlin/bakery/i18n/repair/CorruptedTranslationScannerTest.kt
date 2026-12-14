package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the corruption scan must cover the Thymeleaf
 * templates, not only the articles.
 *
 * A reference-leak that corrupts articles stays **invisible in templates**
 * unless the scan looks at them (`### Gradle-Integration` pasted after a menu
 * label, `(No output)` sentinels in `menu.thyme`/`feed.thyme`). The template
 * planner preserves any copy that differs from the reference, so the corruption
 * is frozen exactly like the article blocks were.
 *
 * These tests exercise the pure domain against a real on-disk layout: the
 * reference `jbake/templates/` and the variant `jbake/i18n/{lang}/templates/`.
 */
class CorruptedTranslationScannerTest {
    private fun siteWithTemplates(): File =
        Files.createTempDirectory("bakery-template-scan").toFile().also {
            it.resolve("jbake/templates").mkdirs()
            it.resolve("jbake/i18n/de/templates").mkdirs()
        }

    private fun scanner(site: File) = CorruptedTranslationScanner(VariantLayout(site.resolve("jbake")))

    @Test
    fun `a leaked reference section in a template is reported`() {
        val site = siteWithTemplates()
        site.resolve("jbake/templates/blog.thyme").writeText("""<li>kotlin</li>""")
        site
            .resolve("jbake/i18n/de/templates/blog.thyme")
            .writeText("""<li>### Gradle-Integration JBake kann in Gradle-Builds integriert werden</li>""")

        assertEquals(listOf("blog.thyme"), scanner(site).scanTemplates("de"))
    }

    @Test
    fun `an llm sentinel in a template is reported`() {
        val site = siteWithTemplates()
        site.resolve("jbake/templates/menu.thyme").writeText("""<span>Accueil</span>""")
        site.resolve("jbake/i18n/de/templates/menu.thyme").writeText("""<span>(No output)</span>""")

        assertEquals(listOf("menu.thyme"), scanner(site).scanTemplates("de"))
    }

    @Test
    fun `a genuinely translated template is not reported`() {
        val site = siteWithTemplates()
        site.resolve("jbake/templates/blog.thyme").writeText("""<li>kotlin</li>""")
        site.resolve("jbake/i18n/de/templates/blog.thyme").writeText("""<li>Kotlin</li>""")
        site.resolve("jbake/templates/menu.thyme").writeText("""<span>Accueil</span>""")
        site.resolve("jbake/i18n/de/templates/menu.thyme").writeText("""<span>Startseite</span>""")

        assertEquals(emptyList(), scanner(site).scanTemplates("de"))
    }

    @Test
    fun `a template marker that the reference also carries is not reported`() {
        val site = siteWithTemplates()
        site.resolve("jbake/templates/post.thyme").writeText("""<p>### Gradle Integration est documenté ici.</p>""")
        site
            .resolve("jbake/i18n/de/templates/post.thyme")
            .writeText("""<p>### Gradle Integration ist hier dokumentiert.</p>""")

        assertEquals(emptyList(), scanner(site).scanTemplates("de"))
    }

    @Test
    fun `a template absent from the reference tree is ignored`() {
        val site = siteWithTemplates()
        site.resolve("jbake/templates/blog.thyme").writeText("""<li>kotlin</li>""")
        site.resolve("jbake/i18n/de/templates/blog.thyme").writeText("""<li>Kotlin</li>""")
        site.resolve("jbake/i18n/de/templates/extra.thyme").writeText("""<li>### Freies</li>""")

        assertEquals(emptyList(), scanner(site).scanTemplates("de"))
    }

    @Test
    fun `no template variant yields no corruption`() {
        val site = siteWithTemplates()

        assertEquals(emptyList(), scanner(site).scanTemplates("ja"))
    }

    @Test
    fun `the article scan reports a corrupted article`() {
        val site = siteWithTemplates()
        site.resolve("jbake/content/blog").mkdirs()
        site.resolve("jbake/i18n/de/content/blog").mkdirs()
        site.resolve("jbake/content/blog/a.adoc").writeText("._Public cible :_\nDéveloppeurs Kotlin.")
        site
            .resolve("jbake/i18n/de/content/blog/a.adoc")
            .writeText("._Zielgruppe :_ ### Gradle Integration JBake can be integrated.")

        assertEquals(listOf("blog/a.adoc"), scanner(site).scan("de"))
    }

    @Test
    fun `the article scan ignores an untranslated path`() {
        val site = siteWithTemplates()
        site.resolve("jbake/content/blog").mkdirs()
        site.resolve("jbake/i18n/de/content/blog").mkdirs()
        site.resolve("jbake/content/blog/a.adoc").writeText("Texte propre.")
        site.resolve("jbake/content/blog/b.adoc").writeText("Texte propre.")
        site.resolve("jbake/i18n/de/content/blog/a.adoc").writeText("Sauberer Text.")

        assertEquals(emptyList(), scanner(site).scan("de"))
    }
}
