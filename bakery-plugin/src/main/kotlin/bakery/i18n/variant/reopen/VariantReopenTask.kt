package bakery.i18n.variant.reopen

import bakery.i18n.repair.resolveLanguages
import bakery.i18n.variant.VariantLayout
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
 * BKY-SITE-STRUCTURES / US-9g (partie 2) — reopens frozen work state so the next
 * translation delta retries exactly what is still wrong (Ink Economy Law).
 *
 * Four predicates, one primitive (evict the file-level and/or block-level work
 * state): reference prose still verbatim (`FROZEN_PROSE`), a broken PlantUML
 * label (`BROKEN_DIAGRAMS`), an LLM refusal (`REFUSALS`) and a diagram whose prose
 * is still in the reference language (`INCOMPLETE_DIAGRAMS`). A dry-run scan is
 * always available; the write variant touches only the measured paths.
 */
@DisableCachingByDefault(because = "Reads the site corpus and rewrites its translation work state")
public abstract class VariantReopenTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeRoot: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val languages: Property<String>

    @get:Input
    public abstract val referenceLanguage: Property<String>

    @get:Input
    public abstract val kind: Property<String>

    @get:Input
    public abstract val write: Property<Boolean>

    @get:OutputFile
    public abstract val reportFile: RegularFileProperty

    @TaskAction
    public fun run() {
        val layout = VariantLayout(bakeRoot.get().asFile)
        val reference = referenceLanguage.get()
        val selected = resolveLanguages(languages.orNull, layout, reference)
        val lines = mutableListOf<String>()
        selected.forEach { language -> lines += reopen(language, layout, reference) }

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"))
        val mode = if (write.get()) "reopened" else "pending (dry-run)"
        logger.lifecycle("[$name] $mode: ${lines.size} path(s) across ${selected.size} language(s)")
        lines.forEach { logger.lifecycle("[$name]   $it") }
    }

    private fun reopen(
        language: String,
        layout: VariantLayout,
        reference: String,
    ): List<String> =
        when (kind.get().uppercase()) {
            FROZEN_PROSE -> {
                val reopener = FrozenProseReopener(layout)
                val paths = if (write.get()) reopener.reopen(language) else reopener.scan(language)
                paths.map { "$language $it" }
            }
            BROKEN_DIAGRAMS -> {
                val reopener = BrokenDiagramReopener(layout, reference)
                if (write.get()) {
                    val result = reopener.reopenBlockState(language)
                    result.reopened.map { "$language $it" } +
                        result.neutralised.map { "$language $it (neutralised)" }
                } else {
                    reopener.scan(language).map { "$language $it" }
                }
            }
            REFUSALS -> {
                val reopener = RefusalReopener(layout)
                val paths = if (write.get()) reopener.reopen(language) else reopener.scan(language)
                paths.map { "$language $it" }
            }
            INCOMPLETE_DIAGRAMS -> {
                val reopener = IncompleteDiagramReopener(layout, reference)
                val scan = reopener.scan(language)
                val divergent = scan.divergent.map { "$language $it (divergent)" }
                if (write.get()) {
                    reopener.neutralizeDivergent(language)
                    reopener.reopen(language).map { "$language $it" } + divergent
                } else {
                    scan.incomplete.flatMap { (relative, indices) ->
                        indices.sorted().map { "$language $relative -> $it" }
                    } + divergent
                }
            }
            else -> error("Unknown reopen kind '${kind.get()}'")
        }

    public companion object {
        public const val FROZEN_PROSE: String = "FROZEN_PROSE"
        public const val BROKEN_DIAGRAMS: String = "BROKEN_DIAGRAMS"
        public const val REFUSALS: String = "REFUSALS"
        public const val INCOMPLETE_DIAGRAMS: String = "INCOMPLETE_DIAGRAMS"
    }
}
