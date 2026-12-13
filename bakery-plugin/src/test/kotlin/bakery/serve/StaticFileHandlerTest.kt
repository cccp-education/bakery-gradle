package bakery.serve

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-6 — the pure resolution rules of the static server:
 * traversal rejection, `index.html` mapping, canonical containment and MIME.
 */
class StaticFileHandlerTest {
    @Test
    fun `decodes percent encoding and windows separators`() {
        assertThat(StaticFileHandler.decodePath("/a%20b/c.html")).isEqualTo("/a b/c.html")
        assertThat(StaticFileHandler.decodePath("/a\\b.html")).isEqualTo("/a/b.html")
    }

    @Test
    fun `root maps to the index page`(
        @TempDir root: File,
    ) {
        index(root)

        val resolution = StaticFileHandler.resolve(root, "/")

        assertThat(resolution).isInstanceOf(StaticFileHandler.Resolution.Found::class.java)
        val found = resolution as StaticFileHandler.Resolution.Found
        assertThat(found.file.name).isEqualTo("index.html")
        assertThat(found.contentType).isEqualTo("text/html; charset=utf-8")
    }

    @Test
    fun `a directory maps to its index page`(
        @TempDir root: File,
    ) {
        write(root, "blog/index.html", "<html>blog</html>")

        val resolution = StaticFileHandler.resolve(root, "/blog/")

        assertThat(resolution).isInstanceOf(StaticFileHandler.Resolution.Found::class.java)
        assertThat((resolution as StaticFileHandler.Resolution.Found).file.name).isEqualTo("index.html")
    }

    @Test
    fun `a nested file keeps its content type`(
        @TempDir root: File,
    ) {
        write(root, "assets/style.css", "body{}")

        val found = StaticFileHandler.resolve(root, "/assets/style.css") as StaticFileHandler.Resolution.Found

        assertThat(found.contentType).isEqualTo("text/css; charset=utf-8")
    }

    @Test
    fun `a missing file is not found`(
        @TempDir root: File,
    ) {
        index(root)

        val resolution = StaticFileHandler.resolve(root, "/missing.html")

        assertThat(resolution).isEqualTo(StaticFileHandler.Resolution.NotFound("/missing.html"))
    }

    @Test
    fun `an empty directory path is not found`(
        @TempDir root: File,
    ) {
        root.resolve("empty").mkdirs()

        val resolution = StaticFileHandler.resolve(root, "/empty/")

        assertThat(resolution).isEqualTo(StaticFileHandler.Resolution.NotFound("/empty/"))
    }

    @Test
    fun `a parent segment is a bad request`(
        @TempDir root: File,
    ) {
        index(root)

        assertThat(StaticFileHandler.resolve(root, "/../etc/passwd"))
            .isEqualTo(StaticFileHandler.Resolution.BadRequest("/../etc/passwd"))
        assertThat(StaticFileHandler.resolve(root, "/a/../b.html"))
            .isEqualTo(StaticFileHandler.Resolution.BadRequest("/a/../b.html"))
    }

    @Test
    fun `the mime table covers the baked tree extensions`() {
        assertThat(StaticFileHandler.contentTypeOf("index.html")).isEqualTo("text/html; charset=utf-8")
        assertThat(StaticFileHandler.contentTypeOf("app.js")).isEqualTo("text/javascript; charset=utf-8")
        assertThat(StaticFileHandler.contentTypeOf("data.json")).isEqualTo("application/json; charset=utf-8")
        assertThat(StaticFileHandler.contentTypeOf("feed.xml")).isEqualTo("application/xml; charset=utf-8")
        assertThat(StaticFileHandler.contentTypeOf("logo.svg")).isEqualTo("image/svg+xml")
        assertThat(StaticFileHandler.contentTypeOf("photo.WEBP")).isEqualTo("image/webp")
        assertThat(StaticFileHandler.contentTypeOf("font.woff2")).isEqualTo("font/woff2")
        assertThat(StaticFileHandler.contentTypeOf("page.find")).isEqualTo("application/octet-stream")
        assertThat(StaticFileHandler.contentTypeOf("README")).isEqualTo("application/octet-stream")
    }

    private fun index(root: File) {
        write(root, "index.html", "<html>home</html>")
    }

    private fun write(
        root: File,
        relative: String,
        content: String,
    ) {
        val file = root.resolve(relative)
        file.parentFile.mkdirs()
        file.writeText(content)
    }
}
