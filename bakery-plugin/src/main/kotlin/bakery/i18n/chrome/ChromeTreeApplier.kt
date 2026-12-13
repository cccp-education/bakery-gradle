package bakery.i18n.chrome

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9d — the result of one chrome pass over a site tree.
 *
 * Paths are bake-root relative (`templates/post.thyme`,
 * `i18n/en/templates/post.thyme`); [skipped] lists the languages whose variant
 * directory is absent (partial corpus — a language is never created).
 */
data class ChromeTreeReport(
    val changed: List<String>,
    val unchanged: List<String>,
    val skipped: List<String>,
) {
    val inspected: List<String> get() = changed + unchanged

    val isSuccess: Boolean get() = true
}

/**
 * CHE-SITE-MODELS US-9d — applies one surface rewrite to every template of every
 * language of a baked tree.
 *
 * The seven site surfaces (navigation, footer, home, blog, article, contact,
 * contact-form legend) carried the same traversal: reference tree + each
 * `i18n/{lang}/` variant, `templates/<file>` probes, a missing directory or
 * template skipped, Ink Economy no-op on a converged file, and a
 * changed/unchanged/skipped report. The rewrite itself stays a consumer concern:
 * the caller supplies the [languages] to visit, the surface [templates] and the
 * per-language [rewrite] (typically a `ChromeRewrite` over the surface's slots
 * and label catalog).
 *
 * Pure orchestration with a thin filesystem boundary: no Gradle, no LLM.
 */
class ChromeTreeApplier(
    private val layout: VariantLayout,
    private val defaultLanguage: String,
    private val write: Boolean = true,
    /** Root the report paths are relative to (defaults to the bake root). */
    private val reportRoot: File = layout.bakeRoot,
) {
    fun apply(
        languages: List<String>,
        templates: List<String>,
        rewrite: (template: String, language: String) -> String,
    ): ChromeTreeReport {
        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        languages.forEach { language ->
            val dir =
                if (language == defaultLanguage) {
                    layout.referenceTemplates
                } else {
                    if (!layout.variant(language).isDirectory) {
                        skipped += language
                        return@forEach
                    }
                    layout.templates(language)
                }

            templates.forEach { template ->
                val file = dir.resolve(template)
                if (!file.isFile) return@forEach

                val before = file.readText()
                val after = rewrite(before, language)
                val relative = file.toRelativeString(reportRoot)
                if (after != before) {
                    if (write) file.writeText(after)
                    changed += relative
                } else {
                    unchanged += relative
                }
            }
        }

        return ChromeTreeReport(changed = changed, unchanged = unchanged, skipped = skipped)
    }
}
