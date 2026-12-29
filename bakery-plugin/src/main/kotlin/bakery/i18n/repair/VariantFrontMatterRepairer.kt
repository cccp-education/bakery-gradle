package bakery.i18n.repair

import contracts.i18n.LanguageCatalog

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the deterministic repair of a variant article
 * frontmatter.
 *
 * The structural keys the block translator cannot reach:
 *
 *  - `:toc-title:` keeps the reference value (`Table des matières`, `Sommaire`)
 *    in every language → a reference-language heading shipped on a translated
 *    article. The labels are a finite interface dataset owned by the **site**
 *    (policy in data), so the repairer takes them as a lookup: [tocTitleFor].
 *  - `:jbake-lang:` can keep the reference code after a re-translation, or be
 *    dropped by the model; a variant must declare its own language.
 *  - `:lang: rtl` must be present for a right-to-left language and absent
 *    otherwise. A translation interrupted before the RTL injection would
 *    otherwise ship an RTL article without direction (or a stale `rtl`).
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public class VariantFrontMatterRepairer(
    private val tocTitleFor: (String) -> String,
) {
    public fun localizeTocTitle(
        text: String,
        language: String,
    ): String {
        val label = tocTitleFor(language)
        return TOC_TITLE.replace(text) { ":toc-title: $label" }
    }

    /**
     * Restores the AsciiDoc title of a **page** (`:jbake-type: blog`/`page`) that
     * translation emptied (`= `). JBake silently drops such a page from the bake,
     * so `{lang}/blog.html` is never produced.
     *
     * The title is the page template's localized `<h1>` ([templateTitle]), never
     * invented: when it is absent the text is returned unchanged and the caller
     * reports the variant. An article (`:jbake-type: post`) is never repaired —
     * its title is editorial content. Idempotent: a non-blank title is untouched.
     */
    public fun ensurePageTitle(
        text: String,
        templateTitle: String?,
    ): String {
        if (!isPageWithEmptyTitle(text)) return text
        val title = templateTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return text
        return EMPTY_TITLE_LINE.replaceFirst(text, "= ${Regex.escapeReplacement(title)}")
    }

    /** True when [text] is a page whose AsciiDoc title is blank (`= `). */
    public fun isPageWithEmptyTitle(text: String): Boolean =
        PAGE_TYPE.containsMatchIn(text) &&
            text.lineSequence().firstOrNull()?.let { EMPTY_TITLE_LINE.matches(it.trimEnd()) } == true

    public fun normalizeJbakeLang(
        text: String,
        language: String,
    ): String {
        val normalized = JBAKE_LANG.replace(text) { ":jbake-lang: $language" }
        return when {
            JBAKE_LANG.containsMatchIn(normalized) -> normalized
            !hasFrontMatter(normalized) -> normalized
            else -> insertBeforeImagesDir(normalized, ":jbake-lang: $language")
        }
    }

    public fun normalizeDirection(
        text: String,
        language: String,
    ): String {
        val rtl = LanguageCatalog.findByCode(language)?.rtl == true
        return if (rtl) {
            val normalized = LANG_LINE.replace(text) { ":lang: rtl" }
            when {
                LANG_LINE.containsMatchIn(normalized) -> normalized
                !hasFrontMatter(normalized) -> normalized
                else -> insertBeforeImagesDir(normalized, ":lang: rtl")
            }
        } else {
            LANG_LINE_WITH_BREAK.replace(text) { "" }
        }
    }

    private fun hasFrontMatter(text: String): Boolean = text.lineSequence().any { it.startsWith(":jbake-") || it.startsWith(":imagesdir:") }

    private fun insertBeforeImagesDir(
        text: String,
        line: String,
    ): String {
        val lines = text.lines().toMutableList()
        val imagesDir = lines.indexOfFirst { it.startsWith(":imagesdir:") }
        val insertAt = if (imagesDir >= 0) imagesDir else lines.indexOfFirst { it.isBlank() }.let { if (it < 0) lines.size else it }
        lines.add(insertAt, line)
        return lines.joinToString("\n")
    }

    private companion object {
        /** Anchored on the attribute line only, so prose mentioning the key is never rewritten. */
        val TOC_TITLE = Regex("(?m)^:toc-title:[^\\r\\n]*")
        val JBAKE_LANG = Regex("(?m)^:jbake-lang:[^\\r\\n]*")
        val LANG_LINE = Regex("(?m)^:lang:[^\\r\\n]*")
        val LANG_LINE_WITH_BREAK = Regex("(?m)^:lang:[^\\r\\n]*(?:\\r?\\n)?")

        /** A page (index page) declaration — never an article (`post`). */
        val PAGE_TYPE = Regex("(?m)^:jbake-type:\\s*(?:blog|page)\\s*$")

        /** An empty AsciiDoc title line (`= `). */
        val EMPTY_TITLE_LINE = Regex("(?m)^=[ \\t]*$")
    }
}
