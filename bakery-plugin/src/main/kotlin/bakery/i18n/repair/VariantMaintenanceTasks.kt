package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.util.Properties

/**
 * BKY-SITE-STRUCTURES / US-9g — the deterministic repair of the variant articles
 * the translation delta cannot reach, as a Gradle task.
 *
 * `scanVariantDefects` is the dry-run, `repairVariantDefects` writes only the
 * files a repair actually changed (second pass is a byte-identical no-op). The
 * `toc-title` label dataset stays **site data**: it is read from a Java
 * properties file (`language=label`), never hardcoded in the engine.
 *
 * Domain with narrow I/O: reads the corpus, writes the repaired article; no LLM.
 */
@DisableCachingByDefault(because = "Reads the site corpus and repairs it in place")
public abstract class VariantDefectRepairTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeRoot: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val languages: Property<String>

    @get:Input
    public abstract val referenceLanguage: Property<String>

    @get:Internal
    public abstract val tocTitleLabels: RegularFileProperty

    @get:Input
    public abstract val write: Property<Boolean>

    @get:OutputFile
    public abstract val reportFile: RegularFileProperty

    @TaskAction
    public fun run() {
        val layout = VariantLayout(bakeRoot.get().asFile)
        val reference = referenceLanguage.get()
        val selected = resolveLanguages(languages.orNull, layout, reference)
        val labels = readLabels(tocTitleLabels.get().asFile)
        val repairer =
            VariantDefectRepairer(
                layout = layout,
                tocTitleFor = { language ->
                    labels[language]
                        ?: throw GradleException(
                            "No toc-title label for '$language' — add it to " +
                                "${tocTitleLabels.get().asFile.path} (language=label).",
                        )
                },
            )
        val changed = linkedMapOf<String, List<String>>()
        selected.forEach { language ->
            val paths = if (write.get()) repairer.repair(language) else repairer.scan(language)
            if (paths.isNotEmpty()) changed[language] = paths
        }
        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText(
            buildString {
                appendLine(if (write.get()) "# repaired" else "# to repair (dry-run)")
                changed.forEach { (language, paths) ->
                    paths.forEach { appendLine("$language $it") }
                }
            },
        )
        val total = changed.values.sumOf { it.size }
        val mode = if (write.get()) "repaired" else "to repair (dry-run)"
        logger.lifecycle("[$name] $mode: $total article(s) across ${changed.size} language(s)")
        changed.forEach { (language, paths) ->
            paths.forEach { logger.lifecycle("[$name]   $language/$it") }
        }
    }

    private fun readLabels(file: File): Map<String, String> {
        if (!file.isFile) {
            throw GradleException(
                "Missing toc-title labels file: ${file.path} — declare one line per language " +
                    "(`de=Inhaltsverzeichnis`). The label dataset is site data.",
            )
        }
        val properties = Properties()
        file.reader(Charsets.UTF_8).use(properties::load)
        return properties.stringPropertyNames().associateWith { properties.getProperty(it).trim() }
    }
}

/**
 * BKY-SITE-STRUCTURES / US-9g — corruption maintenance as Gradle tasks.
 *
 * `scanCorruptedTranslations` reports the corrupted articles and templates of
 * every targeted language (source-aware leak markers and LLM sentinels);
 * `purgeCorruptedTranslations` removes the frozen block checksums of the
 * corrupted articles and rebuilds a corrupted template from its reference (the
 * next delta then re-translates it — Ink Economy Law).
 */
@DisableCachingByDefault(because = "Reads and purges the site corpus")
public abstract class CorruptedTranslationTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val bakeRoot: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val languages: Property<String>

    @get:Input
    public abstract val referenceLanguage: Property<String>

    @get:Input
    public abstract val purge: Property<Boolean>

    @get:OutputFile
    public abstract val reportFile: RegularFileProperty

    @TaskAction
    public fun run() {
        val layout = VariantLayout(bakeRoot.get().asFile)
        val selected = resolveLanguages(languages.orNull, layout, referenceLanguage.get())
        val scanner = CorruptedTranslationScanner(layout)
        val purger = if (purge.get()) CorruptedTranslationPurger(layout) else null
        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        val lines = mutableListOf<String>()
        selected.forEach { language ->
            val articles = if (purger != null) purger.purgeCorrupted(language) else scanner.scan(language)
            val templates = if (purger != null) purger.purgeCorruptedTemplates(language) else scanner.scanTemplates(language)
            articles.forEach { lines += "$language article $it" }
            templates.forEach { lines += "$language template $it" }
        }
        report.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"))
        val mode = if (purge.get()) "purged" else "corrupted"
        logger.lifecycle("[$name] $mode: ${lines.size} path(s)")
        lines.forEach { logger.lifecycle("[$name]   $it") }
    }
}

/**
 * The languages to process: an explicit CSV (`-PvariantLanguages=de,en`) or the
 * variant directories discovered next to the reference.
 */
internal fun resolveLanguages(
    csv: String?,
    layout: VariantLayout,
    referenceLanguage: String,
): List<String> {
    val explicit =
        csv
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    return if (explicit.isNotEmpty()) explicit.distinct().sorted() else layout.discoverLanguages(referenceLanguage)
}
