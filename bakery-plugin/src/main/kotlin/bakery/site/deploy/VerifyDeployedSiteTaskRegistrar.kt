package bakery.site.deploy

import org.gradle.api.Project

/**
 * SS-7-6 — registers `verifyDeployedSite` unconditionally (no `site.yml`
 * required, a model without a `deployment` section is a strict no-op).
 *
 * Configuration (`-P`) mirrors the structure/appearance tasks:
 * `siteStructureRoot` (default `.`) and `siteStructureModel` (default
 * `<root>/site.model.yml`).
 */
object VerifyDeployedSiteTaskRegistrar {
    fun Project.registerVerifyDeployedSiteTask() {
        tasks.register("verifyDeployedSite", VerifyDeployedSiteTask::class.java) { task ->
            val structureRoot = providers.gradleProperty("siteStructureRoot").getOrElse(".")
            val modelProperty = providers.gradleProperty("siteStructureModel")
            val modelPath = modelProperty.getOrElse("$structureRoot/site.model.yml")
            task.siteRoot.convention(layout.projectDirectory.dir(structureRoot))
            task.modelFile.convention(layout.projectDirectory.file(modelPath))
        }
    }
}
