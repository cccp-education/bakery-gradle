package bakery.site.appearance

import bakery.BakeryConstants
import bakery.i18n.variant.VariantLayout
import bakery.site.structure.SiteStructureYaml
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — applies the appearance pipeline declared in
 * `site.model.yml` to a site tree.
 *
 * The task is the Gradle entry point of [AppearanceApplier]; the site declares its
 * passes, catalogs, slots, anchors and markers as data, so no site keeps a build
 * script for what are shared bakery mechanics. A model without an `appearance`
 * section is a strict no-op, so registering the task unconditionally is safe.
 *
 * Languages come from the model (`i18n.languages`, reference from `i18n.source`);
 * when the model declares none, the site tree itself is the source of truth
 * ([VariantLayout.discoverLanguages]). The bake root is `structure.bakeRoot`.
 */
@DisableCachingByDefault(because = "Rewrites the site templates and bake trees in place")
public abstract class ApplySiteAppearanceTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val siteRoot: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val modelFile: RegularFileProperty

    init {
        group = BakeryConstants.TRANSFORM_GROUP
        description = "Applies the appearance pipeline (chrome, hreflang, search, langswitch, contact legend, pagefind, header) declared in site.model.yml."
    }

    @TaskAction
    public fun apply() {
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

        val spec =
            model.appearance ?: run {
                logger.lifecycle("[applySiteAppearance] no 'appearance' section in $modelPath — no-op")
                return
            }

        val site = siteRoot.get().asFile
        val layout = VariantLayout(site.resolve(model.structure.bakeRoot))
        val defaultLanguage = model.i18n.source
        val languages =
            model.i18n.languages
                .ifEmpty { listOf(defaultLanguage) + layout.discoverLanguages(defaultLanguage) }
                .distinct()

        val report =
            AppearanceApplier(
                layout = layout,
                siteRoot = site,
                languages = languages,
                defaultLanguage = defaultLanguage,
                labelsRoot = site.resolve(spec.labelsRoot),
            ).apply(spec)

        report.steps.forEach { step ->
            logger.lifecycle(
                "[applySiteAppearance] ${step.step.wire}: " +
                    "${step.changed.size} changed, ${step.unchanged.size} unchanged, ${step.skipped.size} skipped",
            )
        }
        logger.lifecycle("[applySiteAppearance] ${report.steps.size} pass(es), ${report.changed} file(s) rewritten")
    }
}
