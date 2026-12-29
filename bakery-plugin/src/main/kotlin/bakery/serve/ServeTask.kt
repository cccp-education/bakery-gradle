package bakery.serve

import bakery.BakeryConstants
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.util.concurrent.CountDownLatch

/**
 * BKY-VARIANT-BAKE-DIAGRAMS US-2 / CHE-BAKERY-EXTRACT US-6 — serve the **baked**
 * tree, never re-bake it.
 *
 * The former `serve` launched `org.jbake.launcher.Main -s`: it re-baked the
 * reference from `jbake.properties` (where `asciidoctor.option.requires` is
 * commented out) and overwrote the faithful output with raw `@startuml`
 * listings. This task serves the directory produced by `bake` + `bakeVariants`
 * read-only (reference at the root, variants under `{lang}/`).
 *
 * US-6 moved the HTTP mechanics to [StaticSiteServer] so the standalone
 * [ServeMain] and this task are the same server; the task keeps only the
 * Gradle lifecycle (validation, blocking latch, logging).
 */
@DisableCachingByDefault(because = "Long-running local HTTP server — no outputs")
public abstract class ServeTask : DefaultTask() {
    @get:Internal
    public abstract val root: DirectoryProperty

    @get:Input
    public abstract val port: Property<Int>

    init {
        group = BakeryConstants.INFO_GROUP
        description = "Serves the baked site locally."
        port.convention(8820)
    }

    @TaskAction
    public fun serve() {
        val dir = root.orNull?.asFile ?: throw GradleException("[serve] Répertoire de bake non configuré.")
        if (!dir.isDirectory) {
            throw GradleException("[serve] Répertoire de bake introuvable : ${dir.absolutePath}")
        }

        val listenPort = port.get()
        val server =
            try {
                StaticSiteServer.start(dir, listenPort)
            } catch (e: Exception) {
                throw GradleException("[serve] Impossible d'écouter sur le port $listenPort : ${e.message}", e)
            }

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
            try {
                Runtime.getRuntime().removeShutdownHook(hook)
            } catch (_: IllegalStateException) {
                // The JVM is already shutting down: there is no hook left to remove.
            }
        }
    }
}
