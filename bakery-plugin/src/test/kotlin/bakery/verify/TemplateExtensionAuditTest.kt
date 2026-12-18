package bakery.verify

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals

/**
 * SS-8c — template sources must carry the `thyme` extension, hidden files ignored.
 */
class TemplateExtensionAuditTest {
    @field:TempDir
    lateinit var templates: File

    private fun write(name: String) = templates.resolve(name).writeText("<html></html>")

    @Test
    fun `thyme templates pass`() {
        write("index.thyme")
        write("menu.thyme")

        assertEquals(emptyList(), TemplateExtensionAudit.audit(templates))
    }

    @Test
    fun `a non-thyme template is reported, hidden files ignored`() {
        write("index.thyme")
        write("page.html")
        write(".hidden")

        assertEquals(
            listOf(TemplateExtensionAudit.WrongExtension("page.html", ".html")),
            TemplateExtensionAudit.audit(templates),
        )
    }

    @Test
    fun `an absent templates directory is reported`() {
        assertEquals(
            listOf(TemplateExtensionAudit.WrongExtension(TemplateExtensionAudit.MISSING_DIRECTORY, "")),
            TemplateExtensionAudit.audit(templates.resolve("missing")),
        )
    }
}
