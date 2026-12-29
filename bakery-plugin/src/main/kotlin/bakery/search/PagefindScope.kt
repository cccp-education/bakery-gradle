package bakery.search

/**
 * CHE-SITE-MODELS US-9f — one Pagefind scope rule: a structural anchor and the
 * attribute it must carry.
 */
public data class PagefindScopeRule(
    val name: String,
    val anchor: Regex,
    val attribute: String,
)

/**
 * CHE-SITE-MODELS US-9f — scopes what Pagefind indexes on a page.
 *
 * Without a `data-pagefind-body`, Pagefind indexes the whole `<body>`: the
 * navigation, the footer and the search modal pollute every excerpt. The scope is
 * structural and the rules are caller data (which anchor carries which
 * attribute), so a consumer keeps its markup conventions while the mechanics stay
 * shared.
 *
 * Idempotent and no-op on a template that carries none of the anchors (a page
 * without navigation, or a variant with a different structure, is left
 * byte-identical).
 *
 * Pure function: text in, text out. No I/O, no Gradle, no LLM.
 */
public object PagefindScope {
    public fun apply(
        template: String,
        rules: List<PagefindScopeRule>,
    ): PagefindScopeResult {
        var output = template
        val changed = mutableListOf<String>()

        rules.forEach { rule ->
            val match = rule.anchor.find(output) ?: return@forEach
            if (match.value.contains(rule.attribute)) return@forEach

            val tagged = match.value.dropLast(1) + " " + rule.attribute + ">"
            output = output.replaceRange(match.range, tagged)
            changed += rule.name
        }

        return PagefindScopeResult(output, changed)
    }
}

/** The result of one Pagefind scope pass. */
public data class PagefindScopeResult(
    val output: String,
    val changed: List<String>,
)
