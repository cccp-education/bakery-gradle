package bakery.site.deploy

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SS-7-6 — blank diagram detection over the source corpus. */
class DiagramIntegrityAuditTest {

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
        val root = Files.createTempDirectory("bakery-diagram-audit").toFile()
        write(
            root,
            "jbake/content/blog/a/images/blank.svg",
            "<svg xmlns='http://www.w3.org/2000/svg'><g xmlns=''><text>x</text></g></svg>",
        )
        write(
            root,
            "jbake/content/blog/a/images/ok.svg",
            "<svg xmlns='http://www.w3.org/2000/svg'><text>hi</text></svg>",
        )
        return root
    }

    private fun audit(
        root: File,
        baseline: Set<String> = emptySet(),
    ) = DiagramIntegrityAudit.audit(
        layout = VariantLayout(root.resolve("jbake")),
        languages = listOf("fr", "de"),
        referenceLanguage = "fr",
        baseline = baseline,
    )

    @Test
    fun `a blank svg is reported`() {
        val violations = audit(site())

        assertEquals(1, violations.size)
        assertTrue(violations.single().path.endsWith("blank.svg"))
    }

    @Test
    fun `a documented blank is tolerated`() {
        val root = site()
        val path = "content/blog/a/images/blank.svg"

        assertEquals(emptyList(), audit(root, setOf(path)))
    }

    @Test
    fun `a baseline text ignores comments`() {
        assertEquals(setOf("a", "b"), DiagramIntegrityAudit.baselineEntries("# known\n a \nb # inline\n"))
    }
}
