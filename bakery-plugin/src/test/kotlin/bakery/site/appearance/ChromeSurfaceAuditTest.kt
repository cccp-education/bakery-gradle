package bakery.site.appearance

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SS-7-6 — the read-only chrome-surface audit. */
class ChromeSurfaceAuditTest {

    private fun write(
        file: File,
        text: String,
    ) {
        file.parentFile.mkdirs()
        file.writeText(text, Charsets.UTF_8)
    }

    private fun site(variantLabel: String): File {
        val root = Files.createTempDirectory("bakery-chrome-audit").toFile()
        write(root.resolve("i18n/slots.tsv"), "title\t<h1>([^<]+)</h1>\n")
        write(root.resolve("i18n/labels.tsv"), "#title\nfr\t\"Accueil\"\nde\t\"Startseite\"\n")
        write(root.resolve("jbake/templates/menu.thyme"), "<h1>Accueil</h1>\n")
        write(root.resolve("jbake/i18n/de/templates/menu.thyme"), "<h1>$variantLabel</h1>\n")
        return root
    }

    private val surface =
        ChromeSurfaceSpec(
            name = "interface",
            templates = listOf("menu.thyme"),
            slots = "slots.tsv",
            labels = "labels.tsv",
        )

    private fun audit(root: File) =
        ChromeSurfaceAudit.audit(
            layout = VariantLayout(root.resolve("jbake")),
            languages = listOf("fr", "de"),
            defaultLanguage = "fr",
            reportRoot = root.resolve("jbake"),
            labelsRoot = root.resolve("i18n"),
            surfaces = listOf(surface),
        )

    @Test
    fun `a converged surface has no pending slot`() {
        assertEquals(emptyList(), audit(site("Startseite")))
    }

    @Test
    fun `a French label left in a variant is a pending slot`() {
        val violations = audit(site("Accueil"))

        assertEquals(1, violations.size)
        assertEquals("de", violations.single().language)
        assertEquals("title", violations.single().slot)
        assertTrue(violations.single().path.contains("menu.thyme"))
    }
}
