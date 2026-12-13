package bakery.serve

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/**
 * CHE-BAKERY-EXTRACT US-6 — the real HTTP boundary: a baked tree served on
 * `127.0.0.1` (port 0, ephemeral), read-only, with the same answers as the
 * former task and site copies.
 */
class StaticSiteServerTest {
    @Test
    fun `serves the index, a nested page and a 404`(
        @TempDir root: File,
    ) {
        write(root, "index.html", "<html>home</html>")
        write(root, "blog/post.html", "<html>post</html>")

        val server = StaticSiteServer.start(root, 0)
        try {
            val base = "http://127.0.0.1:${server.address.port}"

            val home = get("$base/")
            assertThat(home.status).isEqualTo(200)
            assertThat(home.contentType).isEqualTo("text/html; charset=utf-8")
            assertThat(home.body).isEqualTo("<html>home</html>")

            val post = get("$base/blog/post.html")
            assertThat(post.status).isEqualTo(200)
            assertThat(post.body).isEqualTo("<html>post</html>")

            val missing = get("$base/missing.html")
            assertThat(missing.status).isEqualTo(404)
            assertThat(missing.body).contains("Not found")
            assertThat(missing.contentType).isEqualTo("text/plain; charset=utf-8")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `refuses a root that does not exist`(
        @TempDir root: File,
    ) {
        assertThatThrownBy { StaticSiteServer.start(root.resolve("absent"), 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private data class Response(
        val status: Int,
        val body: String,
        val contentType: String?,
    )

    private fun get(url: String): Response {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        return try {
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            Response(
                status = status,
                body = stream?.bufferedReader()?.use { it.readText() }.orEmpty(),
                contentType = connection.getHeaderField("Content-Type"),
            )
        } finally {
            connection.disconnect()
        }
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
