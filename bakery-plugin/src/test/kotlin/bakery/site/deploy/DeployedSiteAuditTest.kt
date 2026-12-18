package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityBaseline
import bakery.i18n.deploy.DeploymentPolicy
import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SS-7-6 — the deployed-site audit composes the generic deployment guard and
 * the artifact-integrity measurement with the site-owned baseline.
 */
class DeployedSiteAuditTest {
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

    private fun site(variantArticle: String = "= A\n\nHallo Welt.\n\ntoc::[]\n"): File {
        val root = Files.createTempDirectory("bakery-deployed-site").toFile()
        write(root, "jbake/content/blog/a.adoc", "= A\n\nBonjour le monde.\n\ntoc::[]\n")
        write(root, "jbake/templates/footer.thyme", "<footer>groovy.min.js</footer>\n")
        write(root, "jbake/i18n/de/content/blog/a.adoc", variantArticle)
        write(root, "jbake/i18n/de/templates/footer.thyme", "<footer>groovy.min.js</footer>\n")
        write(root, "jbake/i18n/de/templates/header.thyme", "<html lang=\"de\"></html>\n")
        return root
    }

    private fun audit(
        root: File,
        baseline: ArtifactIntegrityBaseline = ArtifactIntegrityBaseline(),
    ) = DeployedSiteAudit.audit(VariantLayout(root.resolve("jbake")), policy, baseline)

    @Test
    fun `a clean deployed site passes`() {
        val report = audit(site())

        assertTrue(report.verdict, "${report.findings} / ${report.undocumented}")
        assertEquals(emptyList(), report.findings)
        assertEquals(emptyList(), report.undocumented)
    }

    @Test
    fun `an undocumented artifact defect fails the gate`() {
        val report = audit(site(variantArticle = "= A\n\nHallo Welt.\n\ntik::[]\n"))

        assertFalse(report.verdict)
        assertEquals(1, report.undocumented.size)
        assertEquals("toc-macro-lost", report.undocumented.single().kind)
    }

    @Test
    fun `a documented artifact defect is tolerated`() {
        val baseline = ArtifactIntegrityBaseline.parse("de|toc-macro-lost|a.adoc\n")

        val report = audit(site(variantArticle = "= A\n\nHallo Welt.\n\ntik::[]\n"), baseline)

        assertEquals(1, report.artifacts.size)
        assertEquals(emptyList(), report.undocumented)
        assertTrue(report.verdict)
    }

    @Test
    fun `a generic deployment finding fails even with a baseline`() {
        val root = site()
        root.resolve("jbake/i18n/de").deleteRecursively()

        val report = audit(root)

        assertFalse(report.verdict)
        assertTrue(report.findings.isNotEmpty())
    }
}
