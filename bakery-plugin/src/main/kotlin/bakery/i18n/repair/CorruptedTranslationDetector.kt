package bakery.i18n.repair

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — detects a corrupted i18n translation.
 *
 * A translation prompt that injects the reference document into every call makes
 * the model paste reference sections inside translated paragraphs
 * (`._Zielgruppe :_ ### Gradle Integration JBake can be …`) and answer some
 * fragments with its own sentinels (`(No output)`, `(No text to translate)`).
 * The corruption is then written and *frozen* by the block checksums, so the
 * delta never picks it up again.
 *
 * The detector compares a target translation against its source and only flags
 * markers the source does not legitimately carry: an article that itself
 * documents `### Gradle Integration` must stay acceptable.
 *
 * Pure function: texts in, verdict out. No I/O, no Gradle, no LLM.
 */
public object CorruptedTranslationDetector {
    /**
     * Fragments that only the injected reference or the model's own machinery
     * can introduce. Every marker is tested source-aware.
     */
    private val LEAK_MARKERS =
        listOf(
            "(no output)",
            "(no text to translate)",
            "### ",
            "jbake gradle plugin",
            "calling the jbake cli",
            "thymeleaf template examples",
            "jbake configuration properties",
        )

    public fun isCorrupted(
        source: String,
        target: String,
    ): Boolean {
        val targetLower = target.lowercase()
        val sourceLower = source.lowercase()
        return LEAK_MARKERS.any { targetLower.contains(it) && !sourceLower.contains(it) }
    }

    public fun corruptedPaths(
        sources: Map<String, String>,
        targets: Map<String, String>,
    ): List<String> =
        sources.keys
            .filter { it in targets }
            .filter { isCorrupted(sources.getValue(it), targets.getValue(it)) }
            .sorted()
}
