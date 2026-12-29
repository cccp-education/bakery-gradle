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
 * Uses `findProperty` (not `providers.gradleProperty`): the plugin is applied by
 * `ProjectBuilder` in unit tests, where a gradle-property provider is not
 * available and an absent property must simply mean "not configured".
 */
public object VerifyBakedTaskRegistrar {
    public fun Project.registerVerifyBakedTasks() {
        val bakeDir = findProperty("verifyBakeDir") as String?
        val referenceDir = findProperty("verifyReferenceDir") as String?
        val languages =
            (findProperty("verifyLanguages") as String?)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
        val baseline = findProperty("verifyBaselineFile") as String?

        tasks.register("verifyBakedVariants", VerifyBakedVariantsTask::class.java) { task ->
            bakeDir?.takeIf { it.isNotBlank() }?.let { task.bakeRoot.set(layout.projectDirectory.dir(it)) }
            referenceDir?.takeIf { it.isNotBlank() }?.let { task.referenceContent.set(layout.projectDirectory.dir(it)) }
            task.languages.set(languages)
        }

        tasks.register("verifyBakedDiagrams", VerifyBakedDiagramsTask::class.java) { task ->
            bakeDir?.takeIf { it.isNotBlank() }?.let { task.bakeRoot.set(layout.projectDirectory.dir(it)) }
            referenceDir?.takeIf { it.isNotBlank() }?.let { task.referenceContent.set(layout.projectDirectory.dir(it)) }
            task.languages.set(languages)
            baseline?.takeIf { it.isNotBlank() }?.let { task.baselineFile.set(layout.projectDirectory.file(it)) }
        }
    }
}
