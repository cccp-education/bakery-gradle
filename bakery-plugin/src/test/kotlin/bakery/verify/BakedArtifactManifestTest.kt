package bakery.verify

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals

/**
 * SS-8c — the baked manifest reports the expected files a bake did not produce.
 */
class BakedArtifactManifestTest {
    @field:TempDir
    lateinit var output: File

    private fun write(path: String) =
        output.resolve(path).apply {
            parentFile.mkdirs()
            writeText("<html></html>")
        }

    @Test
    fun `a complete bake has no missing file`() {
        listOf("index.html", "css/style.css").forEach(::write)
        val manifest = BakedArtifactManifest(pages = listOf("index.html"), assets = listOf("css/style.css"))

        assertEquals(emptyList(), manifest.missing(output))
    }

    @Test
    fun `a missing page or asset is reported`() {
        write("index.html")
        val manifest =
            BakedArtifactManifest(
                pages = listOf("index.html", "catalogue.html"),
                assets = listOf("css/style.css"),
            )

        assertEquals(listOf("catalogue.html", "css/style.css"), manifest.missing(output))
    }

    @Test
    fun `an absent output directory reports every expected file`() {
        val manifest = BakedArtifactManifest(pages = listOf("index.html"), assets = listOf("js/app.js"))

        assertEquals(listOf("index.html", "js/app.js"), manifest.missing(output.resolve("missing")))
    }
}
