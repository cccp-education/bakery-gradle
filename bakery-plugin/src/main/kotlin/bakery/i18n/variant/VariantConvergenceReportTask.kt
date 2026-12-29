package bakery.i18n.variant

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 3) — the convergence dashboard as a task:
 * per-language `PENDING` blocks/files + broken diagrams, written to
 * `build/bakery/convergence-report.adoc`. Replaces ad-hoc shell counting for the
 * metered convergence batch (Ink Economy: read-only, deterministic).
 */
@DisableCachingByDefault(because = "Reads the site work state and writes a diagnostic report")
public abstract class VariantConvergenceReportTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeRoot: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val referenceLanguage: Property<String>

    @get:Input
    public abstract val siteName: Property<String>

    @get:OutputFile
    public abstract val reportFile: RegularFileProperty

    @TaskAction
    public fun run() {
        val layout = VariantLayout(bakeRoot.get().asFile)
        val report = ConvergenceReport.of(layout, referenceLanguage.orNull ?: "fr")
        val rendered = ConvergenceReport.render(report, siteName.get())
        val output = reportFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(rendered)
        val pending = report.sumOf { it.pendingBlocks }
        val converged = report.count { it.converged }
        logger.lifecycle(
            "[$name] ${report.size} language(s), $pending PENDING block(s), $converged/${report.size} converged",
        )
        logger.lifecycle("[$name] report: ${output.absolutePath}")
    }
}
