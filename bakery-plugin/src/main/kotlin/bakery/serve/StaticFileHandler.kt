package bakery.serve

import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * CHE-BAKERY-EXTRACT US-6 — the pure rules of a read-only static file server.
 *
 * Two consumers served the same baked tree: the `serve` Gradle task and a
 * standalone `main` used by a site's `JavaExec` task. Both carried a verbatim
 * copy of the traversal guard, the `index.html` resolution, the canonical
 * containment check and the MIME table. The mechanics live here once; the
 * consumers only bind a socket and log.
 *
 * Domain-pure: a URI path in, a [Resolution] out. No socket, no Gradle, no I/O
 * beyond the file probes the resolution needs.
 */
public object StaticFileHandler {
    public const val INDEX: String = "index.html"

    public sealed interface Resolution {
        /** The request resolves to a readable file under the root. */
        public data class Found(
            val file: File,
            val contentType: String,
        ) : Resolution

        /** A `..` segment — the request tries to escape the root. */
        public data class BadRequest(
            val rawPath: String,
        ) : Resolution

        /** No readable file at that path (or it escapes the root canonically). */
        public data class NotFound(
            val rawPath: String,
        ) : Resolution
    }

    /**
     * Decodes a request URI path: percent-encoding (`%20`) and Windows
     * separators normalised to `/`. Throws on a malformed escape — the HTTP
     * layer maps it to a 400.
     */
    public fun decodePath(rawUriPath: String): String =
        URLDecoder
            .decode(rawUriPath, StandardCharsets.UTF_8)
            .replace('\\', '/')

    /**
     * Resolves [rawUriPath] against [root]: rejects a `..` segment with
     * [Resolution.BadRequest], maps a directory to its `index.html`, and
     * requires the canonical file to stay under the canonical root.
     */
    public fun resolve(
        root: File,
        rawUriPath: String,
    ): Resolution {
        val rawPath = decodePath(rawUriPath)
        if (rawPath.split('/').any { it == ".." }) {
            return Resolution.BadRequest(rawPath)
        }

        val candidate = root.resolve(rawPath.trimStart('/'))
        val file = if (candidate.isDirectory) candidate.resolve(INDEX) else candidate
        if (!file.isFile || !file.canonicalPath.startsWith(root.canonicalPath)) {
            return Resolution.NotFound(rawPath)
        }

        return Resolution.Found(file, contentTypeOf(file.name))
    }

    /** The MIME type served for [fileName], derived from its extension. */
    public fun contentTypeOf(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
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
    }
}
