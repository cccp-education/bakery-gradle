package bakery.i18n.audit

/**
 * CHE-I18N-TREE US-1 — the two signals that a PlantUML diagram did not survive
 * the bake, extracted from cheroliv.com.
 *
 * * [isBlankSvg] — the SVG parsed but cannot paint (an emptied default namespace,
 *   or no drawable primitive);
 * * [isUnconvertedBlock] — a `[plantuml]` block degraded to a literal listing,
 *   leaving `@startuml` visible as text.
 *
 * Pure: strings in, verdict out. No I/O, no Gradle, no LLM.
 */
public object DiagramIntegrity {
    public fun isBlankSvg(svg: String): Boolean {
        if (svg.isBlank()) return true
        if (EMPTIED_NAMESPACE.containsMatchIn(svg)) return true
        return !DRAWABLE.containsMatchIn(svg)
    }

    public fun isUnconvertedBlock(renderedText: String): Boolean = UNCONVERTED_MARKER.containsMatchIn(renderedText)

    private val EMPTIED_NAMESPACE = Regex("""xmlns\s*=\s*(['"])\s*\1""")
    private val DRAWABLE = Regex("""<(text|path|rect|circle|ellipse|line|polyline|polygon|image)\b""")
    private val UNCONVERTED_MARKER = Regex("""@startuml\b""")
}
