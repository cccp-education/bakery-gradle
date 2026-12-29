package bakery.i18n.variant

import org.gradle.api.Project

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 3) — registers the `reportConvergence`
 * diagnostic task unconditionally (no `site.yml` required).
 *
 * Configuration (`-P`) : `variantBakeRoot` (défaut `jbake`), `referenceLanguage`
 * (défaut `fr`), `convergenceSiteName` (défaut `siteName`, puis `site`). Never reads
 * `project.name` (null on a mocked `Project` in the plugin-application tests).
 */
public object VariantConvergenceReportTaskRegistrar {
    public fun Project.registerVariantConvergenceReportTask() {
        val bakeRoot = providers.gradleProperty("variantBakeRoot").orNull ?: "jbake"
        val reference = providers.gradleProperty("referenceLanguage").orNull ?: "fr"
        val siteName =
            providers.gradleProperty("convergenceSiteName").orNull
                ?: providers.gradleProperty("siteName").orNull
                ?: "site"
        tasks.register("reportConvergence", VariantConvergenceReportTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Reports the per-language convergence state (PENDING blocks/files + broken diagrams)"
            task.bakeRoot.set(layout.projectDirectory.dir(bakeRoot))
            task.referenceLanguage.set(reference)
            task.siteName.set(siteName)
            task.reportFile.set(layout.buildDirectory.file("bakery/convergence-report.adoc"))
        }
    }
}
