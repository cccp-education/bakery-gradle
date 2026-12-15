package bakery.verify

import org.gradle.api.Project

/**
 * SS-7-5 — registers `verifyBakedVariants` and `verifyBakedDiagrams`
 * **unconditionally** (a missing bake/reference tree is a strict no-op).
 *
 * Configuration (`-P`) is site data supplied by the caller (the runner):
 * `verifyBakeDir` (bake root), `verifyReferenceDir` (reference content tree),
 * `verifyLanguages` (CSV; empty = every baked language directory) and
 * `verifyBaselineFile` (optional diagram baseline).
 *
 * Uses `getOrElse` (not a `Provider.map` chain): the plugin is applied by
 * `ProjectBuilder` in unit tests where an absent property must not build a
 * mapped provider.
 */
object VerifyBakedTaskRegistrar {
    fun Project.registerVerifyBakedTasks() {
        val bakeDir = providers.gradleProperty("verifyBakeDir").getOrElse("")
        val referenceDir = providers.gradleProperty("verifyReferenceDir").getOrElse("")
        val languages =
            providers
                .gradleProperty("verifyLanguages")
                .getOrElse("")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        val baseline = providers.gradleProperty("verifyBaselineFile").getOrElse("")

        tasks.register("verifyBakedVariants", VerifyBakedVariantsTask::class.java) { task ->
            bakeDir.takeIf { it.isNotBlank() }?.let { task.bakeRoot.set(layout.projectDirectory.dir(it)) }
            referenceDir.takeIf { it.isNotBlank() }?.let { task.referenceContent.set(layout.projectDirectory.dir(it)) }
            task.languages.set(languages)
        }

        tasks.register("verifyBakedDiagrams", VerifyBakedDiagramsTask::class.java) { task ->
            bakeDir.takeIf { it.isNotBlank() }?.let { task.bakeRoot.set(layout.projectDirectory.dir(it)) }
            referenceDir.takeIf { it.isNotBlank() }?.let { task.referenceContent.set(layout.projectDirectory.dir(it)) }
            task.languages.set(languages)
            baseline.takeIf { it.isNotBlank() }?.let { task.baselineFile.set(layout.projectDirectory.file(it)) }
        }
    }
}
