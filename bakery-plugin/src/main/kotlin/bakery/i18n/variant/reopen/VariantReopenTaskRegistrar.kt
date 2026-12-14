package bakery.i18n.variant.reopen

import bakery.BakeryConstants
import org.gradle.api.Project

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 2) — registers the **reopen** tasks
 * unconditionally (no `site.yml` required), one scan/write pair per predicate:
 *
 *  - `scanFrozenProse` / `reopenFrozenProse` ;
 *  - `scanBrokenDiagrams` / `reopenBrokenDiagrams` ;
 *  - `scanRefusals` / `reopenRefusals` ;
 *  - `scanIncompleteDiagrams` / `reopenIncompleteDiagrams`.
 *
 * Configuration (`-P`) : `variantBakeRoot` (défaut `jbake`), `variantLanguages`
 * (CSV, défaut : variantes découvertes), `referenceLanguage` (défaut `fr`).
 */
object VariantReopenTaskRegistrar {
    fun Project.registerVariantReopenTasks() {
        val bakeRoot = providers.gradleProperty("variantBakeRoot").orElse("jbake")
        val languages = providers.gradleProperty("variantLanguages").orElse("")
        val reference = providers.gradleProperty("referenceLanguage").orElse("fr")

        register("FrozenProse", VariantReopenTask.FROZEN_PROSE, "frozen reference prose", bakeRoot, languages, reference)
        register("BrokenDiagrams", VariantReopenTask.BROKEN_DIAGRAMS, "broken PlantUML labels", bakeRoot, languages, reference)
        register("Refusals", VariantReopenTask.REFUSALS, "LLM refusals", bakeRoot, languages, reference)
        register(
            "IncompleteDiagrams",
            VariantReopenTask.INCOMPLETE_DIAGRAMS,
            "diagrams still carrying reference prose",
            bakeRoot,
            languages,
            reference,
        )
    }

    private fun Project.register(
        suffix: String,
        kind: String,
        what: String,
        bakeRoot: org.gradle.api.provider.Provider<String>,
        languages: org.gradle.api.provider.Provider<String>,
        reference: org.gradle.api.provider.Provider<String>,
    ) {
        listOf(false to "scan$suffix", true to "reopen$suffix").forEach { (write, name) ->
            tasks.register(name, VariantReopenTask::class.java) { task ->
                task.group = if (write) BakeryConstants.TRANSFORM_GROUP else BakeryConstants.AUDIT_GROUP
                task.description =
                    "${if (write) "Reopens" else "Reports"} the variant articles with $what" +
                    if (write) " so the next delta retries exactly them" else " (dry-run)"
                task.bakeRoot.set(layout.projectDirectory.dir(bakeRoot))
                task.languages.set(languages)
                task.referenceLanguage.set(reference)
                task.kind.set(kind)
                task.write.set(write)
                task.reportFile.set(layout.buildDirectory.file("bakery/reopen-${suffix.lowercase()}.txt"))
            }
        }
    }
}
