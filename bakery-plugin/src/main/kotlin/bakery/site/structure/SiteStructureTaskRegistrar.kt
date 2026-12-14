package bakery.site.structure

import org.gradle.api.Project

/**
 * BKY-SITE-STRUCTURES SS-5 — registers the structure tasks **unconditionally**
 * (they do not require `site.yml`): `captureSiteStructure` and
 * `verifySiteStructure`.
 */
object SiteStructureTaskRegistrar {
    fun Project.registerSiteStructureTasks() {
        tasks.register("captureSiteStructure", CaptureSiteStructureTask::class.java) { task ->
            task.siteRoot.convention(layout.projectDirectory)
            task.mode.convention("")
            task.sourceLanguage.convention("fr")
            task.languages.convention("")
            task.typeOverrides.convention("")
            task.forbiddenTerms.convention("")
            task.outputFile.convention(layout.buildDirectory.file("bakery/site-structure/site.model.yml"))
        }
        tasks.register("verifySiteStructure", VerifySiteStructureTask::class.java) { task ->
            task.siteRoot.convention(layout.projectDirectory)
            task.modelFile.convention(
                layout.projectDirectory.file(
                    providers.gradleProperty("siteStructureModel").getOrElse("site.model.yml"),
                ),
            )
            task.forbiddenTerms.convention(providers.gradleProperty("siteStructureForbiddenTerms").getOrElse(""))
        }
    }
}
