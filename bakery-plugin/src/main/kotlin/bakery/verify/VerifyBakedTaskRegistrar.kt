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
 */
object VerifyBakedTaskRegistrar {
    fun Project.registerVerifyBakedTasks() {
        val bakeDir = providers.gradleProperty("verifyBakeDir")
        val referenceDir = providers.gradleProperty("verifyReferenceDir")
        val languages =
            providers
                .gradleProperty("verifyLanguages")
                .map { csv -> csv.split(',').map { it.trim() }.filter { it.isNotEmpty() } }
                .orElse(emptyList())
        val baseline = providers.gradleProperty("verifyBaselineFile")

        tasks.register("verifyBakedVariants", VerifyBakedVariantsTask::class.java) { task ->
            task.bakeRoot.set(bakeDir.map { layout.projectDirectory.dir(it) })
            task.referenceContent.set(referenceDir.map { layout.projectDirectory.dir(it) })
            task.languages.set(languages)
        }

        tasks.register("verifyBakedDiagrams", VerifyBakedDiagramsTask::class.java) { task ->
            task.bakeRoot.set(bakeDir.map { layout.projectDirectory.dir(it) })
            task.referenceContent.set(referenceDir.map { layout.projectDirectory.dir(it) })
            task.languages.set(languages)
            baseline.orNull?.let { task.baselineFile.set(layout.projectDirectory.file(it)) }
        }
    }
}
