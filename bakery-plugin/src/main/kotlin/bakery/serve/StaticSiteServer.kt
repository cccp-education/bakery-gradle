package bakery.serve

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

/**
 * CHE-BAKERY-EXTRACT US-6 — the read-only HTTP server of a baked tree.
 *
 * Binds `127.0.0.1` only (the local serve is never exposed), serves the root at
 * `/` and the variants under `{lang}/`, and delegates every decision to
 * [StaticFileHandler]. The caller owns the lifecycle (start, log, stop): the
 * Gradle task waits on a latch, the standalone [ServeMain] blocks the main
 * thread.
 *
 * The former duplication (one copy in `ServeTask`, one in a site `main`) served
 * the same tree with two slightly different bodies; this is the single HTTP
 * boundary of the bakery plugin.
 */
public object StaticSiteServer {
    /** Binds and starts the server; throws when [root] is missing or the port is busy. */
    public fun start(
        root: File,
        port: Int,
    ): HttpServer {
        require(root.isDirectory) { "Bake root not found: ${root.absolutePath}" }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
        server.createContext("/") { exchange -> exchange.serve(root) }
        server.executor = null
        server.start()
        return server
    }

    private fun HttpExchange.serve(root: File) {
        try {
            when (val resolution = StaticFileHandler.resolve(root, requestURI.path.orEmpty())) {
                is StaticFileHandler.Resolution.BadRequest ->
                    respond(400, "Bad request".toByteArray(StandardCharsets.UTF_8), "text/plain; charset=utf-8")
                is StaticFileHandler.Resolution.NotFound ->
                    respond(404, "Not found: ${resolution.rawPath}".toByteArray(StandardCharsets.UTF_8), "text/plain; charset=utf-8")
                is StaticFileHandler.Resolution.Found ->
                    respond(200, resolution.file.readBytes(), resolution.contentType)
            }
        } catch (e: Exception) {
            respond(500, "Server error: ${e.message}".toByteArray(StandardCharsets.UTF_8), "text/plain; charset=utf-8")
        } finally {
            close()
        }
    }

    private fun HttpExchange.respond(
        status: Int,
        body: ByteArray,
        contentType: String,
    ) {
        responseHeaders.set("Content-Type", contentType)
        responseHeaders.set("Cache-Control", "no-store")
        sendResponseHeaders(status, body.size.toLong())
        responseBody.use { it.write(body) }
    }
}
