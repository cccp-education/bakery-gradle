package bakery.site.structure

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * BKY-SITE-STRUCTURES SS-5 — the guarantor of a structure mode.
 *
 * Fails with every finding when the site tree does not honour its
 * `site.model.yml` (contract, directories, templates, content, i18n layout,
 * home section, sub-site mount) or when the model carries a forbidden term.
 */
@DisableCachingByDefault(because = "Verifies the local site tree and model")
public abstract class VerifySiteStructureTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val siteRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val modelFile: RegularFileProperty

    @get:Input
    @get:Optional
    public abstract val forbiddenTerms: Property<String>

    init {
        group = "verification"
        description = "Verify a site tree against its data-free site.model.yml."
    }

    @TaskAction
    public fun verify() {
        val modelPath = modelFile.get().asFile
        if (!modelPath.isFile) {
            throw GradleException("Site model not found: ${modelPath.path}")
        }
        val model =
            try {
                SiteStructureYaml.parse(modelPath.readText())
            } catch (e: Exception) {
                throw GradleException("Invalid site model '${modelPath.path}': ${e.message}", e)
            }

        val terms =
            forbiddenTerms.orNull
                .orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }

        when (
            val verification =
                SiteStructureVerifier.verify(
                    model = model,
                    siteRoot = siteRoot.get().asFile,
                    forbiddenTerms = terms,
                )
        ) {
            is SiteStructureVerification.Valid ->
                logger.lifecycle("[verifySiteStructure] OK — mode=${model.mode.wire}")
            is SiteStructureVerification.Invalid ->
                throw GradleException(
                    "Site structure verification failed:\n" +
                        verification.findings.joinToString("\n") { " - $it" },
                )
        }
    }
}
