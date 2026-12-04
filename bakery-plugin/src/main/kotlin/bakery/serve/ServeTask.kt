package bakery.serve

import bakery.BakeryConstants
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch

/**
 * BKY-VARIANT-BAKE-DIAGRAMS US-2 — serve the **baked** tree, never re-bake it.
 *
 * The former `serve` launched `org.jbake.launcher.Main -s`: it re-baked the
 * reference from `jbake.properties` (where `asciidoctor.option.requires` is
 * commented out) and overwrote the faithful output with raw `@startuml`
 * listings. This task serves the directory produced by `bake` + `bakeVariants`
 * read-only (reference at the root, variants under `{lang}/`).
 */
@DisableCachingByDefault(because = "Long-running local HTTP server — no outputs")
abstract class ServeTask : DefaultTask() {
    @get:Internal
    abstract val root: DirectoryProperty

    @get:Input
    abstract val port: Property<Int>

    init {
        group = BakeryConstants.INFO_GROUP
        description = "Serves the baked site locally."
        port.convention(8820)
    }

    @TaskAction
    fun serve() {
        val dir = root.orNull?.asFile ?: throw GradleException("[serve] Répertoire de bake non configuré.")
        if (!dir.isDirectory) {
            throw GradleException("[serve] Répertoire de bake introuvable : ${dir.absolutePath}")
        }

        val listenPort = port.get()
        val server =
            try {
                HttpServer.create(InetSocketAddress("127.0.0.1", listenPort), 0)
            } catch (e: Exception) {
                throw GradleException("[serve] Impossible d'écouter sur le port $listenPort : ${e.message}", e)
            }
        server.createContext("/") { exchange -> exchange.reply(dir) }
        server.executor = null
        server.start()

        val latch = CountDownLatch(1)
        val hook =
            Thread {
                server.stop(0)
                latch.countDown()
            }
        Runtime.getRuntime().addShutdownHook(hook)
        logger.lifecycle("[serve] Serving ${dir.absolutePath} at http://localhost:$listenPort/ (Ctrl+C to stop)")
        try {
            latch.await()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            server.stop(0)
            runCatching { Runtime.getRuntime().removeShutdownHook(hook) }
        }
    }
}

private fun HttpExchange.reply(root: File) {
    try {
        val rawPath =
            URLDecoder
                .decode(requestURI.path.orEmpty(), StandardCharsets.UTF_8)
                .replace('\\', '/')
        if (rawPath.split('/').any { it == ".." }) {
            respond(400, "Bad request", "text/plain; charset=utf-8")
            return
        }

        val candidate = root.resolve(rawPath.trimStart('/'))
        val file = if (candidate.isDirectory) candidate.resolve("index.html") else candidate
        if (!file.isFile || !file.canonicalPath.startsWith(root.canonicalPath)) {
            respond(404, "Not found: $rawPath", "text/plain; charset=utf-8")
            return
        }
        respond(200, file.readBytes(), contentType(file))
    } catch (e: Exception) {
        respond(500, "Server error: ${e.message}", "text/plain; charset=utf-8")
    } finally {
        close()
    }
}

private fun HttpExchange.respond(
    status: Int,
    body: String,
    contentType: String,
) {
    val bytes = body.toByteArray(StandardCharsets.UTF_8)
    responseHeaders.set("Content-Type", contentType)
    responseHeaders.set("Cache-Control", "no-store")
    sendResponseHeaders(status, bytes.size.toLong())
    responseBody.use { it.write(bytes) }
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

private fun contentType(file: File): String =
    when (file.extension.lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "text/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "xml" -> "application/xml; charset=utf-8"
        "txt" -> "text/plain; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "pdf" -> "application/pdf"
        "wasm" -> "application/wasm"
        else -> "application/octet-stream"
    }
