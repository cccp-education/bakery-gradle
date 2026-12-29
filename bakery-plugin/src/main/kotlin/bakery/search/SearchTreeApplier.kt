package bakery.search

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — the result of one search pass over the site tree.
 */
public data class SearchTreeReport(
    val changed: List<String>,
    val unchanged: List<String>,
) {
    val inspected: List<String> get() = changed + unchanged
}

/**
 * CHE-SITE-MODELS US-9f — applies a per-template search rewrite to the reference
 * and every existing i18n variant.
 *
 * The site duplicated this walk between its Pagefind wiring and its Pagefind
 * scope passes: reference templates first, then each existing variant tree
 * (sorted), a missing template ignored, and Ink Economy no-op on a converged
 * file. The per-file transform and the template list stay caller data (the
 * wiring needs the template name and the variant prefix; the scope only the
 * text).
 *
 * Pure orchestration with a thin filesystem boundary: no Gradle, no engine.
 */
public class SearchTreeApplier(
    private val layout: VariantLayout,
    /** Root the report paths are relative to (defaults to the bake root). */
    private val reportRoot: File = layout.bakeRoot,
) {
    public fun apply(
        templates: List<String>,
        rewrite: (template: String, language: String?, text: String) -> String,
    ): SearchTreeReport {
        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()

        visits().forEach { (language, dir) ->
            if (!dir.isDirectory) return@forEach

            templates.forEach { template ->
                val file = dir.resolve(template)
                if (!file.isFile) return@forEach

                val before = file.readText()
                val after = rewrite(template, language, before)
                val relative = file.toRelativeString(reportRoot)
                if (after == before) {
                    unchanged += relative
                } else {
                    file.writeText(after)
                    changed += relative
                }
            }
        }

        return SearchTreeReport(changed = changed, unchanged = unchanged)
    }

    /** The reference tree (`language = null`) then each existing variant, sorted. */
    private fun visits(): List<Pair<String?, File>> {
        val variants =
            layout.i18nRoot
                .listFiles()
                .orEmpty()
                .filter { it.isDirectory }
                .sortedBy { it.name }
                .map { it.name to layout.templates(it.name) }
        return listOf(null to layout.referenceTemplates) + variants
    }
}
