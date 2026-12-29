package bakery.seo

/**
 * CHE-SITE-MODELS US-9f — injects the multi-language `hreflang` alternate block
 * into a `header.thyme`, with the mechanics the site had duplicated.
 *
 * Two shapes exist in a baked tree, so the injector has two arms:
 *  - a *modern* header computes `canonUri` in an outer `th:block` and carries the
 *    obsolete 3-line `fr`/`en`/`x-default` block; the block is replaced in place
 *    by the self-contained alternate block (the existing canonical link is
 *    preserved — never duplicated);
 *  - a *legacy* header has neither `canonUri` nor a canonical link; a
 *    self-contained block (canonical + alternates) is inserted right after the
 *    `<head>` opening tag.
 *
 * The emitted block is self-contained ([HreflangAlternates.headerBlock] derives
 * its own `hreflangPage`), so it renders identically in the reference and in the
 * per-language bakes. The alternate guard expression (e.g. a `noindex` mirror) is
 * caller data.
 *
 * Idempotent by design (Ink Economy Law): the block is delimited by markers, so a
 * second pass is a strict no-op.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no engine.
 */
public object HreflangBlockInjector {
    private const val INDENT = "        "

    public const val START_MARKER: String = "<!-- che-i18n:hreflang:start -->"
    public const val END_MARKER: String = "<!-- che-i18n:hreflang:end -->"

    private val MARKED_BLOCK =
        Regex(
            "[ \\t]*" + Regex.escape(START_MARKER) + "[\\s\\S]*?" + Regex.escape(END_MARKER),
            RegexOption.MULTILINE,
        )

    /** The obsolete 3-language block (comment through the `x-default` line). */
    private val LEGACY_BLOCK =
        Regex(
            "[ \\t]*<!-- Hreflang alternates FR <-> EN -->\\s*" +
                "<link rel=\"alternate\" hreflang=\"fr\"[^\\n]*\\n" +
                "[ \\t]*<link rel=\"alternate\" hreflang=\"en\"[^\\n]*\\n" +
                "[ \\t]*<link rel=\"alternate\" hreflang=\"x-default\"[^\\n]*",
            RegexOption.MULTILINE,
        )

    private val HEAD_OPEN = Regex("""(\s*<head\b[^>]*>)[^\n]*\n""", RegexOption.MULTILINE)

    public fun inject(
        header: String,
        language: String,
        languages: List<String>,
        defaultLanguage: String,
        alternateGuardExpression: String? = null,
    ): String {
        require(language in languages) { "language '$language' is not in the catalog" }

        // Detect the shape on the header *without* any previously emitted block:
        // a self-contained legacy block defines `canonUri` inside the markers, so
        // a naive contains-check would misclassify it as modern on the second run.
        val withoutMarked = MARKED_BLOCK.replace(header, "")
        val modern = withoutMarked.contains("\${canonUri}")
        val marked =
            if (modern) {
                marked(HreflangAlternates.headerBlock(languages, defaultLanguage, alternateGuardExpression, INDENT))
            } else {
                marked(selfContainedBlock(languages, defaultLanguage, alternateGuardExpression))
            }

        MARKED_BLOCK.find(header)?.let { return header.replace(it.value, marked) }
        LEGACY_BLOCK.find(header)?.let { return header.replace(it.value, marked) }

        // A modern header without the obsolete block (already canonical-only) is
        // left untouched: its canonical link is authoritative and the alternates
        // are the reference build's job. Only the legacy shape needs an insertion.
        if (modern) return header

        HEAD_OPEN.find(header)?.let { match ->
            return header.replaceFirst(match.value, "${match.value}$marked\n")
        }
        return header
    }

    private fun marked(content: String): String = "$INDENT$START_MARKER\n$content\n$INDENT$END_MARKER"

    /**
     * Legacy headers cannot rely on the outer `canonUri`: they must compute it
     * locally. The canonical link is emitted before the alternates, then the
     * self-contained alternate block.
     */
    private fun selfContainedBlock(
        languages: List<String>,
        defaultLanguage: String,
        alternateGuardExpression: String?,
    ): String {
        val canon =
            "$INDENT<th:block th:with=\"canonUri=(\${content.uri != null and content.uri != 'index.html'} ? \${content.uri} : '')\">\n" +
                "$INDENT    <link rel=\"canonical\" th:href=\"\${config.site_host} + \${canonUri}\"/>\n" +
                "$INDENT</th:block>\n"
        return canon +
            HreflangAlternates.headerBlock(languages, defaultLanguage, alternateGuardExpression, INDENT)
    }
}
