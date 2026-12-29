package bakery.serve

import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-6 — standalone entry point of the read-only serve.
 *
 * A site that exposes its baked tree through a Gradle `JavaExec` task no longer
 * needs its own server: it points `mainClass` at `bakery.serve.ServeMainKt` and
 * passes the same arguments.
 *
 * Usage: `--root=<bake directory> [--port=8820]`.
 *
 * The arguments are site data, not policy: the root is the runner's faithful
 * bake (reference at `/`, variants under `{lang}/`), the port only changes the
 * local URL.
 */
public fun main(args: Array<String>) {
    val options =
        args
            .mapNotNull { it.substringAfter("--", "").takeIf { it.isNotEmpty() } }
            .associate { it.substringBefore("=") to it.substringAfter("=", "") }

    val root =
        options["root"]
            ?.let(::File)
            ?.absoluteFile
            ?: error("--root=<bake directory> is required")
    val port = options["port"]?.toIntOrNull() ?: 8820

    val server = StaticSiteServer.start(root, port)

    println("[serve] Serving ${root.absolutePath} at http://localhost:$port/ (Ctrl+C to stop)")

    Runtime.getRuntime().addShutdownHook(
        Thread {
            println("[serve] Stopping")
            server.stop(0)
        },
    )

    Thread.currentThread().join()
}
