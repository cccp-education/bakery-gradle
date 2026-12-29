package bakery.i18n.audit

import java.io.File

/**
 * CHE-I18N-COVERAGE US-4 / SS-7-7 — the documented article-coverage backlog, per
 * language.
 *
 * The site owns the gap it tolerates; bakery owns only the parse/read mechanics.
 * A baseline is **not a ceiling**: it names the exact reference articles a
 * language may still be missing, so a *new* gap fails the build and the file
 * shrinks as a language converges (progress-monotonic).
 *
 * Format — one line per language, comma-separated tree-relative paths (the
 * coverage paths, e.g. `2026/0001_post.adoc`):
 *
 * ```
 * el|2026/0001_post.adoc,2026/0002_post.adoc
 * ```
 *
 * An absent file or resource is an **empty** baseline: any missing article is a
 * genuine regression, never tolerated backlog.
 */
public class LanguageCoverageBaseline(
    private val known: Map<String, Set<String>> = emptyMap(),
) {
    /** The reference articles [language] is documented as still missing. */
    public fun knownMissing(language: String): Set<String> = known[language].orEmpty()

    /** The languages documented as incomplete. A language not listed is complete. */
    public fun incompleteLanguages(): List<String> = known.keys.toList()

    public fun isIncomplete(language: String): Boolean = language in known

    public fun entries(): Map<String, Set<String>> = known

    public companion object {
        /**
         * Reads a baseline from a **site data file**. An absent file is an empty
         * baseline (a complete corpus), never an error: the absence of the file is
         * the site's declaration that nothing is tolerated.
         */
        public fun read(file: File): LanguageCoverageBaseline =
            if (!file.isFile) {
                LanguageCoverageBaseline()
            } else {
                parse(file.readText(Charsets.UTF_8))
            }

        /** Load a baseline resource by its classpath path; absent = empty baseline. */
        public fun load(resourcePath: String): LanguageCoverageBaseline {
            val stream =
                LanguageCoverageBaseline::class.java.getResourceAsStream("/$resourcePath")
                    ?: return LanguageCoverageBaseline()
            return stream.bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
        }

        public fun parse(text: String): LanguageCoverageBaseline {
            val known = mutableMapOf<String, Set<String>>()
            text
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .forEach { line ->
                    val parts = line.split('|')
                    if (parts.size != 2) return@forEach
                    val language = parts[0].trim()
                    val paths =
                        parts[1]
                            .split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toSet()
                    if (language.isNotEmpty() && paths.isNotEmpty()) {
                        known.merge(language, paths) { first, second -> first + second }
                    }
                }
            return LanguageCoverageBaseline(known)
        }

        /** Render the exact baseline text from a measured coverage, deterministic. */
        public fun render(coverage: List<LanguageCoverage>): String =
            coverage
                .filterNot { it.isComplete }
                .sortedBy { it.language }
                .joinToString(separator = "\n", postfix = "\n") { entry ->
                    "${entry.language}|${entry.missing.distinct().sorted().joinToString(",")}"
                }
    }
}
