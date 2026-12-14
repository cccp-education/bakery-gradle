package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the walker that repairs the variant articles
 * the translation delta cannot reach (frozen or structural attributes).
 *
 * Ink Economy Law: a file is written only when a repair actually changed it, so a
 * second pass is a byte-identical no-op. Never-deployed subtrees (`draft`,
 * `.well-known`) are skipped.
 */
class VariantDefectRepairerTest {
    private val labels = mapOf("fr" to "Table des matières", "en" to "Table of Contents", "de" to "Inhaltsverzeichnis")

    private fun layout(site: File) = VariantLayout(site.resolve("jbake"))

    private fun repairer(
        site: File,
        onStructuralDivergence: (String) -> Unit = {},
    ) = VariantDefectRepairer(
        layout = layout(site),
        tocTitleFor = { language -> labels.getValue(language) },
        onStructuralDivergence = onStructuralDivergence,
    )

    private fun site(): File =
        Files.createTempDirectory("bakery-repair").toFile().also {
            it.resolve("jbake/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/content/blog").mkdirs()
            it.resolve("jbake/i18n/en/content/blog").mkdirs()
        }

    private fun article(
        site: File,
        relative: String,
        body: String,
    ): File =
        site.resolve("jbake/content/$relative").also {
            it.parentFile.mkdirs()
            it.writeText(body)
        }

    private fun variant(
        site: File,
        language: String,
        relative: String,
        body: String,
    ): File =
        site.resolve("jbake/i18n/$language/$relative").also {
            it.parentFile.mkdirs()
            it.writeText(body)
        }

    @Test
    fun `repairs the toc title, the language code and the frozen sentinel`() {
        val site = site()
        article(site, "blog/0001.adoc", "= Article\n:toc-title: Table des matières\n\nL'appel reste stable.\n")
        val target =
            variant(
                site,
                "de",
                "content/blog/0001.adoc",
                "= Artikel\n:jbake-lang: fr\n:toc-title: Table des matières\n\nDer Aufruf (Note: Since no French text was provided, there is nothing to translate.) bleibt stabil.\n",
            )

        val repaired = repairer(site).repair("de")

        assertEquals(listOf("blog/0001.adoc"), repaired)
        assertEquals(
            "= Artikel\n:jbake-lang: de\n:toc-title: Inhaltsverzeichnis\n\nDer Aufruf bleibt stabil.\n",
            target.readText(),
        )
    }

    @Test
    fun `the scan is a dry-run`() {
        val site = site()
        article(site, "blog/0001.adoc", "= Article\n:toc-title: Sommaire\n\nTexte.\n")
        val target = variant(site, "de", "content/blog/0001.adoc", "= Artikel\n:toc-title: Sommaire\n\nText.\n")
        val before = target.readText()

        val pending = repairer(site).scan("de")

        assertEquals(listOf("blog/0001.adoc"), pending)
        assertEquals(before, target.readText())
    }

    @Test
    fun `a clean variant is never rewritten`() {
        val site = site()
        article(site, "blog/0001.adoc", "= Article\n:toc-title: Sommaire\n\nTexte.\n")
        val target = variant(site, "de", "content/blog/0001.adoc", "= Artikel\n:toc-title: Inhaltsverzeichnis\n\nText.\n")
        val stamp = target.lastModified()

        val repaired = repairer(site).repair("de")

        assertTrue(repaired.isEmpty(), "no repair expected, got: $repaired")
        assertEquals(stamp, target.lastModified())
    }

    @Test
    fun `the repair is idempotent`() {
        val site = site()
        article(site, "blog/0001.adoc", "= Article\n:toc-title: Table des matières\n\nTexte.\n")
        variant(site, "de", "content/blog/0001.adoc", "= Artikel\n:toc-title: Table des matières\n\nText.\n")
        val repairer = repairer(site)

        assertEquals(1, repairer.repair("de").size)
        assertTrue(repairer.repair("de").isEmpty())
    }

    @Test
    fun `joins a PlantUML label broken by a raw newline`() {
        val site = site()
        article(site, "blog/0003.adoc", "= Article\n\n[plantuml]\n----\n@startuml\nrectangle \"Valid\\nLabel\" as A\n@enduml\n----\n")
        val target =
            variant(
                site,
                "de",
                "content/blog/0003.adoc",
                "= Artikel\n\n[plantuml]\n----\n@startuml\nrectangle \"Gültig\nLabel\" as A\n@enduml\n----\n",
            )

        val repaired = repairer(site).repair("de")

        assertEquals(listOf("blog/0003.adoc"), repaired)
        assertTrue(target.readText().contains("rectangle \"Gültig\\nLabel\" as A"))
    }

    @Test
    fun `restores a table header option lost by translation`() {
        val site = site()
        article(site, "blog/0004.adoc", "= Article\n\n[options=\"header\"]\n|===\n| A | B\n|===\n")
        val target = variant(site, "de", "content/blog/0004.adoc", "= Artikel\n\n|===\n| A | B\n|===\n")

        val repaired = repairer(site).repair("de")

        assertEquals(listOf("blog/0004.adoc"), repaired)
        assertTrue(target.readText().contains("[options=\"header\"]\n|==="))
    }

    @Test
    fun `reports a structurally divergent article without rewriting it`() {
        val site = site()
        article(site, "blog/0005.adoc", "= Article\n\n[options=\"header\"]\n|===\n| A\n|===\n")
        val target = variant(site, "de", "content/blog/0005.adoc", "= Artikel\n\n|===\n| A\n|===\n\n|===\n| B\n|===\n")
        val before = target.readText()
        val divergences = mutableListOf<String>()

        val repaired = repairer(site) { divergences += it }.repair("de")

        assertTrue(repaired.isEmpty(), "a divergent article must not be rewritten, got: $repaired")
        assertEquals(before, target.readText())
        assertEquals(listOf("de/blog/0005.adoc"), divergences)
    }

    @Test
    fun `restores the title of a variant page from its template`() {
        val site = site()
        article(site, "blog.adoc", "author=author\ntype=blog\n~~~~~~\n")
        val template =
            site.resolve("jbake/i18n/de/templates/blog.thyme").also {
                it.parentFile.mkdirs()
                it.writeText("<section><h1 class=\"display-5 fw-bold\">Blog DE</h1></section>\n")
            }
        val target = variant(site, "de", "content/blog.adoc", "= \n@author\n:jbake-type: blog\n:jbake-lang: de\n")
        assertTrue(template.isFile)

        val repaired = repairer(site).repair("de")

        assertEquals(listOf("blog.adoc"), repaired)
        assertTrue(target.readText().startsWith("= Blog DE\n"), target.readText())
    }

    @Test
    fun `never-deployed drafts are skipped`() {
        val site = site()
        site.resolve("jbake/content/draft").mkdirs()
        site.resolve("jbake/i18n/de/content/draft").mkdirs()
        val draft =
            site.resolve("jbake/i18n/de/content/draft/0002.adoc").also {
                it.writeText("= Brouillon\n:toc-title: Sommaire\n\nTexte.\n")
            }

        val repaired = repairer(site).repair("de")

        assertTrue(repaired.isEmpty(), "drafts must never be repaired, got: $repaired")
        assertTrue(draft.readText().contains("Sommaire"))
    }
}
