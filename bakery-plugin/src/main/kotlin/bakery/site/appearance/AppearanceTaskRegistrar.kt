package bakery.site.appearance

import org.gradle.api.Project

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — registers `applySiteAppearance` **unconditionally**
 * (it does not require `site.yml`; a model without an `appearance` section is a
 * strict no-op).
 *
 * Configuration (`-P`) mirrors [bakery.site.structure.SiteStructureTaskRegistrar]:
 * `siteStructureRoot` (default `.`) and `siteStructureModel` (default
 * `<root>/site.model.yml`).
 */
public object AppearanceTaskRegistrar {
    public fun Project.registerAppearanceTasks() {
        tasks.register("applySiteAppearance", ApplySiteAppearanceTask::class.java) { task ->
            val structureRoot = providers.gradleProperty("siteStructureRoot").getOrElse(".")
            val modelProperty = providers.gradleProperty("siteStructureModel")
            val modelPath = modelProperty.getOrElse("$structureRoot/site.model.yml")
            task.siteRoot.convention(layout.projectDirectory.dir(structureRoot))
            task.modelFile.convention(layout.projectDirectory.file(modelPath))
        }
    }
}
