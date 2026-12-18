package bakery.verify

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals

/**
 * SS-8c — local `.html` links must resolve to baked files; external URLs,
 * anchors and assets are ignored.
 */
class LinkIntegrityAuditTest {
    @field:TempDir
    lateinit var output: File

    private fun write(
        path: String,
        text: String,
    ) = output.resolve(path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    @Test
    fun `only local html hrefs are extracted`() {
        val html =
            """
            <a href="about.html">About</a>
            <a href="https://example.org">Ext</a>
            <a href="#top">Top</a>
            <a href="mailto:a@b.c">Mail</a>
            <img src="img/x.svg">
            <a href="blog.html?page=2#x">Blog</a>
            """.trimIndent()

        assertEquals(listOf("about.html", "blog.html"), LinkIntegrityAudit.internalLinks(html))
    }

    @Test
    fun `a link to a missing page is a dead link`() {
        write("index.html", """<a href="about.html">About</a><a href="missing.html">Missing</a>""")
        write("about.html", "<html></html>")

        val dead = LinkIntegrityAudit.audit(output, listOf("index.html", "about.html"))

        assertEquals(listOf(LinkIntegrityAudit.DeadLink("index.html", "missing.html")), dead)
    }

    @Test
    fun `an absent output directory reports every audited page`() {
        val dead = LinkIntegrityAudit.audit(output.resolve("missing"), listOf("index.html"))

        assertEquals(listOf(LinkIntegrityAudit.DeadLink("index.html", "index.html")), dead)
    }
}
