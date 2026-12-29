package bakery.site.structure

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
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
import org.gradle.api.tasks.options.Option
import org.gradle.work.DisableCachingByDefault

/**
 * BKY-SITE-STRUCTURES SS-5 — CLI entry point of [SiteStructureCapturer].
 *
 * Reads the site tree only (no content body, no `site.yml`) and writes the
 * data-free `site.model.yml`. A rejected capture fails the build with the
 * accumulated findings.
 */
@DisableCachingByDefault(because = "Reads the local site tree; output depends on its structure")
public abstract class CaptureSiteStructureTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val siteRoot: DirectoryProperty

    @get:Input
    @get:Option(option = "mode", description = "Structure mode: basic|blog|personal-brand|pos|software-lib")
    public abstract val mode: Property<String>

    @get:Input
    @get:Optional
    @get:Option(option = "sourceLanguage", description = "Two-letter source language (default fr)")
    public abstract val sourceLanguage: Property<String>

    @get:Input
    @get:Optional
    @get:Option(option = "languages", description = "Comma-separated languages for client/baked modes")
    public abstract val languages: Property<String>

    @get:Input
    @get:Optional
    @get:Option(option = "typeOverrides", description = "Comma-separated path=type overrides")
    public abstract val typeOverrides: Property<String>

    @get:Input
    @get:Optional
    @get:Option(option = "forbiddenTerms", description = "Comma-separated private terms the model must not contain")
    public abstract val forbiddenTerms: Property<String>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    init {
        group = "verification"
        description = "Capture a data-free site.model.yml from an existing site tree."
    }

    @TaskAction
    public fun capture() {
        val modeValue = mode.orNull?.trim().orEmpty()
        if (modeValue.isEmpty()) {
            throw GradleException("Missing structure mode. Run with --mode=personal-brand (or blog|basic|pos|software-lib).")
        }
        val structureMode =
            try {
                SiteStructureMode.from(modeValue)
            } catch (e: IllegalArgumentException) {
                throw GradleException(e.message ?: "Unknown structure mode", e)
            }

        val request =
            SiteStructureCaptureRequest(
                siteRoot = siteRoot.get().asFile,
                mode = structureMode,
                sourceLanguage = sourceLanguage.orNull?.trim()?.ifEmpty { "fr" } ?: "fr",
                languages = csv(languages),
                typeOverrides = overrides(typeOverrides),
                forbiddenTerms = csv(forbiddenTerms),
            )

        when (val result = SiteStructureCapturer.capture(request)) {
            is SiteStructureCaptureResult.Captured -> {
                val output = outputFile.get().asFile
                output.parentFile.mkdirs()
                output.writeText(SiteStructureYaml.serialize(result.model))
                logger.lifecycle("[captureSiteStructure] ${output.path}")
                result.notes.forEach { logger.lifecycle("[captureSiteStructure] $it") }
            }
            is SiteStructureCaptureResult.Rejected ->
                throw GradleException(
                    "Site structure capture rejected:\n" +
                        result.findings.joinToString("\n") { " - $it" } +
                        result.notes.joinToString("\n") { "\n[note] $it" },
                )
        }
    }

    private fun csv(property: Property<String>): List<String> =
        property.orNull
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private fun overrides(property: Property<String>): Map<String, String> =
        csv(property).associate { entry ->
            val separator = entry.indexOf('=')
            if (separator <= 0 || separator == entry.lastIndex) {
                throw GradleException("Invalid type override '$entry' (expected path=type)")
            }
            entry.substring(0, separator).trim() to entry.substring(separator + 1).trim()
        }
}
