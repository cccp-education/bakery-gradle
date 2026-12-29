package bakery.search

/**
 * CHE-SITE-MODELS US-9f — wires the headless Pagefind adapter into a blog
 * template.
 *
 * The form stays the chrome-contract surface (the surface's applier translates
 * its placeholder and submit label); the wiring only gives the adapter its two
 * anchors and the bundle path:
 *
 *   - `id="pagefind-search-form"` on the existing search form;
 *   - `data-pagefind-script` resolved per page by Thymeleaf. The reference tree
 *     is served at the site root; an i18n variant is baked as its own root and
 *     then mounted under `{lang}/`, so its bundle path needs a `../` prefix to
 *     reach the single shared `pagefind/` bundle;
 *   - a results container after the form (its translated empty label stays
 *     caller data).
 *
 * The pass is idempotent and structure anchored: a template without a search
 * form (archive, contact, article) is a strict no-op, a wired template is left
 * byte-identical, and duplicate result containers left by an earlier pass are
 * collapsed to the last (hand-authored) one.
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object SearchWiring {
    private val SEARCH_FORM = Regex("""(?s)<form\b[^>]*>.*?</form>""")
    private val RESULTS = Regex("""(?s)<div\s+id="pagefind-results".*?</div>""")
    private val SCRIPT_ATTRIBUTE = Regex("""th:attr="data-pagefind-script=@\{.*?\}"""")

    private val CONTACT_SCRIPT =
        Regex("""<script\s+th:src="@\{\$\{content\.rootpath\} \+ 'js/contact\.js'\}"></script>""")

    public const val SEARCH_SCRIPT: String =
        "<script th:src=\"@{${'$'}{content.rootpath} + 'js/search-pagefind.js'}\"></script>"

    private const val FORM_ID = " id=\"pagefind-search-form\""

    public fun apply(
        template: String,
        bundlePrefix: String = "",
        resultsContainer: String,
    ): SearchWiringResult {
        var output = template
        val changed = mutableListOf<String>()

        output = collapseDuplicateResults(output, changed)

        val match = SEARCH_FORM.findAll(output).firstOrNull { it.value.contains("type=\"search\"") }
        if (match == null) return SearchWiringResult(output, changed)

        val form = match.value
        val script = scriptAttribute(bundlePrefix)
        val wiredForm =
            if (form.contains("id=\"pagefind-search-form\"")) {
                val normalised = SCRIPT_ATTRIBUTE.replace(form) { script }
                if (normalised != form) changed += "script"
                normalised
            } else {
                changed += "form"
                val openEnd = form.indexOf('>')
                form.substring(0, openEnd) + FORM_ID + " " + script + form.substring(openEnd)
            }

        val wired =
            if (RESULTS.containsMatchIn(output)) {
                wiredForm
            } else {
                changed += "results"
                val indent = lineIndent(output, match.range.first)
                wiredForm + "\n" + indent + resultsContainer
            }

        return SearchWiringResult(output.replaceRange(match.range, wired), changed)
    }

    /**
     * The adapter script must be loaded by every language's footer. A reference
     * already carrying it is a no-op; a footer is wired after the shared
     * `contact.js` script, idempotently.
     */
    public fun applyFooter(
        template: String,
        searchScript: String = SEARCH_SCRIPT,
    ): SearchWiringResult {
        if (template.contains("js/search-pagefind.js")) return SearchWiringResult(template, emptyList())

        val match = CONTACT_SCRIPT.find(template) ?: return SearchWiringResult(template, emptyList())
        val indent = lineIndent(template, match.range.first)
        val insertion = "\n" + indent + searchScript
        val end = match.range.last + 1
        return SearchWiringResult(
            template.substring(0, end) + insertion + template.substring(end),
            listOf("footer-script"),
        )
    }

    private fun collapseDuplicateResults(
        template: String,
        changed: MutableList<String>,
    ): String {
        val matches = RESULTS.findAll(template).toList()
        if (matches.size <= 1) return template

        var output = template
        matches.dropLast(1).sortedByDescending { it.range.first }.forEach { duplicate ->
            output = removeLine(output, duplicate.range)
            changed += "results-dedup"
        }
        return output
    }

    private fun removeLine(
        text: String,
        range: IntRange,
    ): String {
        val start = text.lastIndexOf('\n', range.first - 1).let { if (it < 0) 0 else it + 1 }
        val end = text.indexOf('\n', range.last + 1).let { if (it < 0) text.length else it + 1 }
        return text.removeRange(start, end)
    }

    private fun lineIndent(
        template: String,
        position: Int,
    ): String {
        val lineStart = template.lastIndexOf('\n', position - 1) + 1
        return template.substring(lineStart, position).takeWhile { it == ' ' || it == '\t' }
    }

    private fun scriptAttribute(prefix: String): String =
        if (prefix.isBlank()) {
            "th:attr=\"data-pagefind-script=@{${'$'}{content.rootpath} + 'pagefind/pagefind.js'}\""
        } else {
            "th:attr=\"data-pagefind-script=@{'$prefix' + ${'$'}{content.rootpath} + 'pagefind/pagefind.js'}\""
        }
}

/** The result of one Pagefind wiring pass. */
public data class SearchWiringResult(
    val output: String,
    val changed: List<String>,
)
