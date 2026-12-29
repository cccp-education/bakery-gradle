package bakery.seo

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9f — one SEO artifact of one language tree.
 *
 * [path] is relative to the language tree (`templates/header.thyme`,
 * `templates/sitemap.thyme`, `content/robots.txt`); [render] receives the current
 * text and the language and returns the intended text (a no-op returns it
 * unchanged).
 */
public data class HreflangArtifact(
    val path: String,
    val render: (before: String, language: String) -> String,
)

/**
 * CHE-SITE-MODELS US-9f — the result of one SEO language-declaration pass.
 *
 * Paths are report-root relative; [skipped] lists the languages whose variant
 * directory is absent (partial corpus — a language is never created).
 */
public data class HreflangTreeReport(
    val changed: List<String>,
    val unchanged: List<String>,
    val skipped: List<String>,
) {
    val inspected: List<String> get() = changed + unchanged

    val isSuccess: Boolean get() = true
}

/**
 * CHE-SITE-MODELS US-9f — applies the language declaration (hreflang/canonical,
 * sitemap, robots) to every language tree.
 *
 * The traversal is the one the site duplicated between its header, sitemap and
 * robots passes: the reference tree plus each existing variant, a missing file
 * left alone (the partial corpus must not be filled in by the SEO pass), and Ink
 * Economy no-op on a converged file. The artifacts and their content stay
 * consumer data ([HreflangArtifact]).
 *
 * Pure orchestration with a thin filesystem boundary: no Gradle, no engine.
 */
public class HreflangTreeApplier(
    private val layout: VariantLayout,
    private val languages: List<String>,
    private val defaultLanguage: String,
    /** Root the report paths are relative to (defaults to the bake root). */
    private val reportRoot: File = layout.bakeRoot,
) {
    public fun apply(artifacts: List<HreflangArtifact>): HreflangTreeReport {
        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        languages.forEach { language ->
            val dir =
                if (language == defaultLanguage) {
                    layout.bakeRoot
                } else {
                    if (!layout.variant(language).isDirectory) {
                        skipped += language
                        return@forEach
                    }
                    layout.variant(language)
                }

            artifacts.forEach { artifact ->
                val file = dir.resolve(artifact.path)
                if (file.isFile) {
                    val before = file.readText()
                    val after = artifact.render(before, language)
                    val relative = file.toRelativeString(reportRoot)
                    if (after == before) {
                        unchanged += relative
                    } else {
                        file.writeText(after)
                        changed += relative
                    }
                }
            }
        }

        return HreflangTreeReport(changed = changed, unchanged = unchanged, skipped = skipped)
    }
}
