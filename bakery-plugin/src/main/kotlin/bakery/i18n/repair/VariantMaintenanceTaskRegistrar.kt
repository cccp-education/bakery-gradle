package bakery.i18n.repair

import bakery.BakeryConstants
import org.gradle.api.Project

/**
 * BKY-SITE-STRUCTURES / US-9g — registers the **variant maintenance tasks**
 * unconditionally (no `site.yml` required):
 *
 *  - `scanVariantDefects` / `repairVariantDefects` — deterministic frontmatter,
 *    PlantUML label, toc macro, table option and sentinel repairs;
 *  - `scanCorruptedTranslations` / `purgeCorruptedTranslations` — reference-leak
 *    and LLM-sentinel detection/purge (articles + templates).
 *
 * Configuration (`-P`) :
 *  - `variantBakeRoot` (default `jbake`) — JBake source root of the site;
 *  - `variantLanguages` (CSV, default: every `i18n/{lang}/` variant);
 *  - `referenceLanguage` (default `fr`);
 *  - `variantTocTitleLabels` (default `i18n/toc-title-labels.properties`, next to
 *    the bake root) — the `toc-title` label dataset, **site data**.
 */
public object VariantMaintenanceTaskRegistrar {
    public fun Project.registerVariantMaintenanceTasks() {
        val bakeRootProperty = providers.gradleProperty("variantBakeRoot").orNull ?: "jbake"
        val languages = providers.gradleProperty("variantLanguages").orNull ?: ""
        val reference = providers.gradleProperty("referenceLanguage").orNull ?: "fr"
        val labels = providers.gradleProperty("variantTocTitleLabels").orNull ?: "i18n/toc-title-labels.properties"

        tasks.register("scanVariantDefects", VariantDefectRepairTask::class.java) { task ->
            task.group = BakeryConstants.AUDIT_GROUP
            task.description = "Reports the variant articles a deterministic repair would change (dry-run)"
            task.bakeRoot.set(layout.projectDirectory.dir(bakeRootProperty))
            task.languages.set(languages)
            task.referenceLanguage.set(reference)
            task.tocTitleLabels.set(layout.projectDirectory.file(labels))
            task.write.set(false)
            task.reportFile.set(layout.buildDirectory.file("bakery/variant-defects.txt"))
        }

        tasks.register("repairVariantDefects", VariantDefectRepairTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Repairs the variant articles a deterministic repair can reach (Ink Economy: delta only)"
            task.bakeRoot.set(layout.projectDirectory.dir(bakeRootProperty))
            task.languages.set(languages)
            task.referenceLanguage.set(reference)
            task.tocTitleLabels.set(layout.projectDirectory.file(labels))
            task.write.set(true)
            task.reportFile.set(layout.buildDirectory.file("bakery/variant-defects.txt"))
        }

        tasks.register("scanCorruptedTranslations", CorruptedTranslationTask::class.java) { task ->
            task.group = BakeryConstants.AUDIT_GROUP
            task.description = "Reports corrupted translations (reference leak, LLM sentinels) in articles and templates"
            task.bakeRoot.set(layout.projectDirectory.dir(bakeRootProperty))
            task.languages.set(languages)
            task.referenceLanguage.set(reference)
            task.purge.set(false)
            task.reportFile.set(layout.buildDirectory.file("bakery/corrupted-translations.txt"))
        }

        tasks.register("purgeCorruptedTranslations", CorruptedTranslationTask::class.java) { task ->
            task.group = BakeryConstants.TRANSFORM_GROUP
            task.description = "Purges the frozen work state of corrupted translations so the next delta re-translates them"
            task.bakeRoot.set(layout.projectDirectory.dir(bakeRootProperty))
            task.languages.set(languages)
            task.referenceLanguage.set(reference)
            task.purge.set(true)
            task.reportFile.set(layout.buildDirectory.file("bakery/corrupted-translations.txt"))
        }
    }
}
