package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — one untranslated chrome slot of one template.
 *
 * [path] is report-root relative (`jbake/i18n/es/templates/menu.thyme`), [slot]
 * is the slot name the anchor targeted.
 */
public data class ChromeSlotViolation(
    val path: String,
    val slot: String,
)

/**
 * CHE-SITE-MODELS US-9d-2 — the generic **chrome contract**: every slot of every
 * template of every variant carries exactly the native label of the language.
 *
 * The site carried six near-identical contracts (article, blog, contact, footer,
 * home, interface); each walked the same tree and asked **the applier it mirrors**
 * which slots were still pending. Reusing the applier is the invariant: the
 * guard and the repair can never disagree on what "converged" means.
 *
 * The rewrite mechanics and the labels stay consumer data: the caller supplies
 * the surface [templates] and a [pendingSlots] callback (typically
 * `applier.apply(text, labels).changedSlots`). A language with no variant
 * directory is skipped, and a template a variant does not ship is a no-op: the
 * partial corpus is a legitimate state.
 *
 * Pure domain: reads the tree, no Gradle, no LLM.
 */
public object ChromeContract {
    public fun verify(
        layout: VariantLayout,
        languages: List<String>,
        referenceLanguage: String,
        templates: List<String>,
        reportRoot: File = layout.bakeRoot,
        pendingSlots: (text: String, template: String, language: String) -> List<String>,
    ): List<ChromeSlotViolation> {
        val violations = mutableListOf<ChromeSlotViolation>()

        languages.forEach { language ->
            val dir =
                if (language == referenceLanguage) {
                    layout.referenceTemplates
                } else {
                    layout.templates(language)
                }
            if (!dir.exists()) return@forEach

            templates.forEach { template ->
                val file = dir.resolve(template)
                if (!file.isFile) return@forEach

                val relative = file.toRelativeString(reportRoot)
                pendingSlots(file.readText(), template, language).forEach { slot ->
                    violations += ChromeSlotViolation(relative, slot)
                }
            }
        }

        return violations
    }
}
