package bakery.verify

import java.io.File

/**
 * SS-7-5 — the **baked HTML** diagram contract (ported verbatim from cheroliv.com).
 *
 * A `[plantuml]` block whose translation broke PlantUML syntax degrades to a
 * literal listing: the rendered HTML still carries the `@startuml` marker instead
 * of an `<img>`/SVG. The page is green in every source-level guard and broken in
 * the browser.
 *
 * The check is correlated with the reference: only a page whose source carries a
 * real `[plantuml]` block is expected to have converted it. A deliberate
 * `[source,plantuml]` example is not flagged (its marker is expected in the HTML).
 *
 * Pure domain: reads the reference `.adoc` and the baked HTML, no Gradle, no LLM.
 */
public object BakedDiagramOutput {
    /** A real PlantUML block (`[plantuml…]`), never a `[source,plantuml]` example. */
    private val PLANTUML_BLOCK = Regex("(?m)^\\[plantuml\\b")

    /** The PlantUML source marker that must never survive into rendered output. */
    private val UNCONVERTED_MARKER = Regex("""@startuml\b""")

    /**
     * The baked pages of [language] that still show a PlantUML source marker while
     * their reference has a `[plantuml]` block, sorted (relative to `{lang}/`).
     */
    public fun degradedPages(
        bakeRoot: File,
        language: String,
        referenceContent: File,
    ): List<String> {
        val languageRoot = bakeRoot.resolve(language)
        if (!languageRoot.isDirectory || !referenceContent.isDirectory) return emptyList()
        return languageRoot
            .walkTopDown()
            .filter { it.isFile && it.extension == "html" }
            .mapNotNull { page ->
                val relative = page.relativeTo(languageRoot).path
                val reference = referenceContent.resolve(relative.removeSuffix(".html") + ".adoc")
                if (!reference.isFile || !PLANTUML_BLOCK.containsMatchIn(reference.readText())) {
                    return@mapNotNull null
                }
                if (isUnconvertedBlock(page.readText())) relative else null
            }.sorted()
            .toList()
    }

    /** The rendered text still carries the raw `@startuml` marker. */
    public fun isUnconvertedBlock(renderedText: String): Boolean = UNCONVERTED_MARKER.containsMatchIn(renderedText)
}
