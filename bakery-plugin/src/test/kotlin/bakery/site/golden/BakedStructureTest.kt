package bakery.site.golden

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * CHE-SITE-DATA-ONLY SS-7-2 — the structural parity harness fingerprints a baked
 * page by roles/slots (tags, `id`, `class`, `data-*`) and ignores prose, scripts,
 * styles and comments; the comparison reports missing/added/drifted pages.
 */
class BakedStructureTest {
    @Test
    fun `the prose is ignored but the structure is not`() {
        val a = "<main><p class=\"lead\">Bonjour le monde</p><div id=\"hero\"></div></main>"
        val b = "<main><p class=\"lead\">Hello world</p><div id=\"hero\"></div></main>"
        val c = "<main><p class=\"lead\">Bonjour le monde</p><div id=\"other\"></div></main>"

        assertEquals(BakedStructure.digest(a), BakedStructure.digest(b))
        assertNotEquals(BakedStructure.digest(a), BakedStructure.digest(c))
    }

    @Test
    fun `scripts styles and comments are ignored`() {
        val plain = "<html><body><section class=\"hero\"></section></body></html>"
        val noisy =
            "<html><!-- c --><style>.x{}</style><body><script>var x = 1;</script>" +
                "<section class=\"hero\"></section></body></html>"

        assertEquals(BakedStructure.digest(plain), BakedStructure.digest(noisy))
    }

    @Test
    fun `data attributes carry the slots`() {
        val a = "<div data-slot=\"hero\"></div>"
        val b = "<div data-slot=\"blog\"></div>"

        assertNotEquals(BakedStructure.digest(a), BakedStructure.digest(b))
    }

    @Test
    fun `attributes may be single quoted or unquoted`() {
        val double = "<div id=\"hero\" class=\"lead\" data-slot=\"x\"></div>"
        val single = "<div id='hero' class='lead' data-slot='x'></div>"
        val unquoted = "<div id=hero class=lead data-slot=x></div>"

        assertEquals(BakedStructure.digest(double), BakedStructure.digest(single))
        assertEquals(BakedStructure.digest(double), BakedStructure.digest(unquoted))
    }

    @Test
    fun `a greater-than inside a quoted value never splits the tag`() {
        val a = "<div data-x=\"a>b\" class=\"c\"></div>"
        val b = "<div class=\"c\" data-x=\"a>b\"></div>"

        assertEquals(BakedStructure.digest(a), BakedStructure.digest(b))
    }

    @Test
    fun `the manifest walks the html pages with relative paths`() {
        val root = Files.createTempDirectory("bakery-baked").toFile()
        write(root, "index.html", "<main class=\"home\"></main>")
        write(root, "de/index.html", "<main class=\"home\"></main>")
        write(root, "css/app.css", "body{}")

        val manifest = BakedStructure.manifest(root)

        assertEquals(setOf("index.html", "de/index.html"), manifest.keys)
    }

    @Test
    fun `render and parse round-trip`() {
        val manifest = mapOf("b.html" to "d2", "a.html" to "d1")
        val text = BakedStructure.render(manifest)

        assertTrue(text.startsWith("a.html\td1"))
        assertEquals(manifest, BakedStructure.parse(text))
    }

    @Test
    fun `compare reports missing added and drifted pages`() {
        val golden = mapOf("a.html" to "1", "b.html" to "2")
        val current = mapOf("a.html" to "1", "b.html" to "3", "c.html" to "4")

        val findings = BakedStructure.compare(golden, current)

        assertEquals(
            setOf(
                BakedStructureFinding(BakedStructureDefect.STRUCTURE_DRIFT, "b.html"),
                BakedStructureFinding(BakedStructureDefect.ADDED_PAGE, "c.html"),
            ),
            findings.toSet(),
        )
    }

    @Test
    fun `a missing page is reported and an identical tree is clean`() {
        val golden = mapOf("a.html" to "1", "b.html" to "2")

        assertEquals(
            listOf(BakedStructureFinding(BakedStructureDefect.MISSING_PAGE, "b.html")),
            BakedStructure.compare(golden, mapOf("a.html" to "1")),
        )
        assertEquals(emptyList(), BakedStructure.compare(golden, golden))
    }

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
}
