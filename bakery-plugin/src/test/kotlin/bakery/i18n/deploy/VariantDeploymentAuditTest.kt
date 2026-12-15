package bakery.i18n.deploy

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CHE-DEPLOY-MINCE (US-1→US-4) — the generic deployment guard, ported verbatim
 * from cheroliv.com. Each test isolates one predicate on a minimal on-disk site;
 * [VariantDeploymentAudit.verify] is the orchestrator under test.
 */
class VariantDeploymentAuditTest {
    private val policy =
        DeploymentPolicy(
            supportedLanguages = listOf("fr", "de"),
            referenceLanguage = "fr",
            excludePrefixes = listOf("draft", ".well-known"),
            neutralAttributes = setOf("Email", "GitHub"),
            neutralSegments = setOf("Contact", "Blog"),
            machineTemplates = setOf("feed.thyme"),
            blogIndexPath = "blog.adoc",
            pageTypeAttribute = ":jbake-type:",
            footerTemplatePath = "templates/footer.thyme",
            footerMarker = "groovy.min.js",
        )

    private fun write(
        root: File,
        path: String,
        text: String,
    ) {
        root.resolve(path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun site(): File {
        val root = Files.createTempDirectory("bakery-deploy").toFile()
        write(root, "jbake/content/blog/a.adoc", "= A\n\nBonjour le monde.\n")
        write(root, "jbake/templates/footer.thyme", "<footer>groovy.min.js</footer>\n")
        write(root, "jbake/i18n/de/content/blog/a.adoc", "= A\n\nHallo Welt.\n")
        write(root, "jbake/i18n/de/templates/footer.thyme", "<footer>groovy.min.js</footer>\n")
        write(root, "jbake/i18n/de/templates/header.thyme", "<html lang=\"de\"></html>\n")
        return root
    }

    private fun findings(root: File): List<DeploymentFinding> = VariantDeploymentAudit.verify(VariantLayout(root.resolve("jbake")), policy)

    private fun defects(root: File): Set<DeploymentDefect> = findings(root).map { it.defect }.toSet()

    @Test
    fun `a clean site has no finding`() {
        assertEquals(emptyList(), findings(site()))
    }

    @Test
    fun `a missing reference tree is reported`() {
        val root = site()
        root.resolve("jbake").deleteRecursively()
        assertEquals(listOf(DeploymentFinding(DeploymentDefect.MISSING_DIRECTORY, "jbake")), findings(root))
    }

    @Test
    fun `a missing variant is reported`() {
        val root = site()
        root.resolve("jbake/i18n/de").deleteRecursively()
        assertEquals(listOf(DeploymentFinding(DeploymentDefect.MISSING_VARIANT, "de")), findings(root))
    }

    @Test
    fun `a missing footer template is reported`() {
        val root = site()
        root.resolve("jbake/i18n/de/templates/footer.thyme").delete()
        assertEquals(setOf(DeploymentDefect.MISSING_TEMPLATE), defects(root))
    }

    @Test
    fun `a footer without the structural marker drifts`() {
        val root = site()
        write(root, "jbake/i18n/de/templates/footer.thyme", "<footer>other</footer>\n")
        assertTrue(DeploymentDefect.STRUCTURAL_DRIFT in defects(root))
    }

    @Test
    fun `an empty title is reported`() {
        val root = site()
        write(root, "jbake/i18n/de/content/blog/a.adoc", "= \n\nHallo Welt.\n")
        assertEquals(setOf(DeploymentDefect.VARIANT_EMPTY_TITLE), defects(root))
    }

    @Test
    fun `a draft empty title is excluded`() {
        val root = site()
        write(root, "jbake/i18n/de/content/draft/x.adoc", "= \n\nHallo.\n")
        assertTrue(DeploymentDefect.VARIANT_EMPTY_TITLE !in defects(root))
    }

    @Test
    fun `a blog index without jbake-type is reported`() {
        val root = site()
        write(root, "jbake/i18n/de/content/blog.adoc", "= Blog\n\nHallo.\n")
        assertTrue(DeploymentDefect.VARIANT_MISSING_PAGE_TYPE in defects(root))
    }

    @Test
    fun `a wrong html lang is reported`() {
        val root = site()
        write(root, "jbake/i18n/de/templates/header.thyme", "<html lang=\"fr\"></html>\n")
        assertTrue(DeploymentDefect.WRONG_HTML_LANG in defects(root))
    }

    @Test
    fun `a byte-identical French template is reported`() {
        val root = site()
        write(root, "jbake/templates/contact.thyme", "<p>Envoyer le message</p>\n")
        write(root, "jbake/i18n/de/templates/contact.thyme", "<p>Envoyer le message</p>\n")
        assertTrue(DeploymentDefect.UNTRANSLATED_TEMPLATE in defects(root))
    }

    @Test
    fun `a machine template copy is not reported`() {
        val root = site()
        write(root, "jbake/templates/feed.thyme", "<p>Envoyer le message</p>\n")
        write(root, "jbake/i18n/de/templates/feed.thyme", "<p>Envoyer le message</p>\n")
        assertTrue(DeploymentDefect.UNTRANSLATED_TEMPLATE !in defects(root))
    }

    @Test
    fun `an untranslated attribute is reported`() {
        val root = site()
        write(root, "jbake/templates/contact.thyme", "<input placeholder=\"Nom\" alt=\"Hallo\">\n")
        write(root, "jbake/i18n/de/templates/contact.thyme", "<input placeholder=\"Nom\" alt=\"Name\">\n")
        assertTrue(DeploymentDefect.UNTRANSLATED_ATTRIBUTE in defects(root))
    }

    @Test
    fun `an untranslated visible text is reported`() {
        val root = site()
        write(
            root,
            "jbake/templates/contact.thyme",
            "<p>Envoyer le message maintenant</p>\n<p>Premier paragraphe</p>\n",
        )
        write(
            root,
            "jbake/i18n/de/templates/contact.thyme",
            "<p>Envoyer le message maintenant</p>\n<p>Erster Absatz</p>\n",
        )
        assertTrue(DeploymentDefect.UNTRANSLATED_TEXT in defects(root))
    }

    @Test
    fun `a byte-identical article is reported`() {
        val root = site()
        write(root, "jbake/i18n/de/content/blog/a.adoc", "= A\n\nBonjour le monde.\n")
        assertTrue(DeploymentDefect.UNTRANSLATED_ARTICLE in defects(root))
    }

    @Test
    fun `a missing article is reported`() {
        val root = site()
        root.resolve("jbake/i18n/de/content/blog/a.adoc").delete()
        assertEquals(setOf(DeploymentDefect.MISSING_ARTICLE), defects(root))
    }

    @Test
    fun `a carried French paragraph is reported`() {
        val root = site()
        write(root, "jbake/i18n/de/content/blog/a.adoc", "= A\n\nBonjour le monde.\n\nEine neue Zeile.\n")
        assertTrue(DeploymentDefect.UNTRANSLATED_ARTICLE_TEXT in defects(root))
    }
}
