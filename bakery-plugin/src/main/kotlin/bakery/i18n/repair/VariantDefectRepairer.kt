package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — repairs the variant articles the translation
 * delta cannot reach.
 *
 * The block delta only re-translates what changed or is `PENDING`. Two defect
 * classes survive a converged delta and ship to production:
 *
 *  - **structural attributes** the translator never rewrites (`:toc-title:`,
 *    `:jbake-lang:`) — a reference-language heading on a translated article;
 *  - **frozen model sentinels** inside prose blocks already stored `TRANSLATED`
 *    (`(Note: Since no French text was provided…)`, `(no output)`).
 *
 * Re-translating those articles would burn a metered budget for a finite dataset
 * and a deterministic cleanup (Ink Economy Law). This walker applies the pure
 * repairs of [VariantFrontMatterRepairer] and [LlmSentinelStripper] and writes a
 * file **only when it actually changed**, so a second pass is a byte-identical
 * no-op. Never-deployed subtrees (`draft`, `.well-known`) are skipped, mirroring
 * the translation pipeline.
 *
 * The label dataset stays on the site (`policy in data`): callers provide
 * [tocTitleFor]. Domain with narrow I/O: reads the corpus, writes the repaired
 * article; no Gradle, no LLM.
 */
public class VariantDefectRepairer(
    private val layout: VariantLayout,
    tocTitleFor: (String) -> String,
    private val frontMatter: VariantFrontMatterRepairer = VariantFrontMatterRepairer(tocTitleFor),
    private val sentinels: LlmSentinelStripper = LlmSentinelStripper(),
    private val tocMacro: TocMacroRestorer = TocMacroRestorer,
    private val tableOptions: TableOptionsRestorer = TableOptionsRestorer,
    private val onStructuralDivergence: (String) -> Unit = {},
) {
    /** Reference-relative paths of [language] that a repair would change (dry-run), sorted. */
    public fun scan(language: String): List<String> = walk(language, write = false)

    /** Repairs [language] in place and returns the changed reference-relative paths, sorted. */
    public fun repair(language: String): List<String> = walk(language, write = true)

    private fun walk(
        language: String,
        write: Boolean,
    ): List<String> {
        val variantContent = layout.content(language)
        if (!variantContent.isDirectory) return emptyList()
        val referenceContent = layout.referenceContent

        return variantContent
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            .mapNotNull { variant ->
                val relative = variant.relativeTo(variantContent).path
                if (isExcluded(relative)) return@mapNotNull null
                val before = variant.readText()
                val source =
                    referenceContent
                        .resolve(relative)
                        .takeIf { it.isFile }
                        ?.readText()
                        .orEmpty()
                // A page whose title translation emptied (`= `) is absent from the
                // bake; restore it from the page template `<h1>` (read lazily:
                // articles never need a template lookup).
                val templateTitle =
                    if (frontMatter.isPageWithEmptyTitle(before)) {
                        pageTitleTemplate(language, relative)
                    } else {
                        null
                    }
                val after = repairText(before, source, language, "$language/$relative", templateTitle)
                if (after == before) return@mapNotNull null
                if (write) variant.writeText(after)
                relative
            }.sorted()
            .toList()
    }

    private fun repairText(
        text: String,
        source: String,
        language: String,
        relative: String,
        templateTitle: String?,
    ): String {
        // Remove the mistranslated toc lines first: they parse as description lists
        // and shift every following block index (the delta then duplicates the
        // diagram blocks). The repair is reference-aware.
        val withCleanToc = TocMacroCleaner.clean(source, text)
        val withJoinedLabels = PlantumlLabelJoiner.join(withCleanToc)
        // A provider can drop the closing quote of a label (`"83px`): the joiner
        // refuses an odd-quote block, so close the quote at the end of the line
        // deterministically (never re-translate a finite defect).
        val withClosedQuotes = DiagramQuoteCloser.closeOpenQuotes(source, withJoinedLabels)
        // The model drops the toc macro (it is not prose): restore it from the
        // reference, before the first section.
        val withTocMacro = tocMacro.restore(source, withClosedQuotes)
        val withLocalizedTitle = frontMatter.localizeTocTitle(withTocMacro, language)
        val withNormalizedLang = frontMatter.normalizeJbakeLang(withLocalizedTitle, language)
        val withDirection = frontMatter.normalizeDirection(withNormalizedLang, language)
        // Restore the AsciiDoc title of a page emptied by translation, from the page
        // template `<h1>` (never invented).
        val withPageTitle = frontMatter.ensurePageTitle(withDirection, templateTitle)
        // Restore the table attributes the model dropped (`options="header"`, lost
        // `cols`). A structurally divergent article (table count mismatch) is
        // reported and left untouched.
        val tableRestoration = tableOptions.restore(source, withPageTitle)
        if (tableRestoration.divergent) onStructuralDivergence(relative)
        return sentinels.strip(tableRestoration.text, source)
    }

    /**
     * The localized `<h1>` of the page template matching [relative] (`blog.adoc` →
     * `templates/blog.thyme`), or `null` when the template is absent / has no `<h1>`.
     */
    private fun pageTitleTemplate(
        language: String,
        relative: String,
    ): String? {
        val base = relative.substringAfterLast('/').removeSuffix(".adoc")
        val template = layout.templates(language).resolve("$base.thyme")
        if (!template.isFile) return null
        return PageTitleTemplate.extract(template.readText())
    }

    /** Never-deployed reference subtrees, mirrored from the translation pipeline. */
    private fun isExcluded(relativePath: String): Boolean = EXCLUDE_PREFIXES.any { relativePath == it || relativePath.startsWith("$it/") }

    public companion object {
        public val EXCLUDE_PREFIXES: List<String> = listOf("draft", ".well-known")
    }
}
