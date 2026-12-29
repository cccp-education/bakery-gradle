package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the documented **artifact-integrity backlog**.
 *
 * A translated corpus is rarely converged: the review measured the same
 * structural debt in every language (lost `toc::[]`, lost `options="header"`,
 * refusal sentences, duplicated sections). A blocking gate on such a corpus
 * would be red everywhere and would teach nothing. A **named baseline** is the
 * right instrument: it lists the exact `(language, kind, article)` triples
 * already known, so a **new** deviation fails immediately, and the file shrinks
 * as the corpus is repaired (progress-monotonic).
 *
 * Format — one line per `(language, kind)`, comma-separated article paths:
 *
 * ```
 * en|toc-macro-lost|2019/0003_post.adoc,2019/0004_post.adoc
 * ```
 *
 * The resource path and the file itself stay site data (the caller passes its
 * resource path); the borough owns only the parse/render mechanics.
 */
public class ArtifactIntegrityBaseline(
    private val known: Map<Pair<String, String>, Set<String>> = emptyMap(),
) {
    /** True when [path] is documented as carrying [kind] in [language]. */
    public fun permits(
        language: String,
        kind: String,
        path: String,
    ): Boolean = known[language to kind]?.contains(path) == true

    public fun entries(): Map<Pair<String, String>, Set<String>> = known

    public companion object {
        /** Load a baseline resource by its classpath path; absent = empty baseline. */
        public fun load(resourcePath: String): ArtifactIntegrityBaseline {
            val stream =
                ArtifactIntegrityBaseline::class.java.getResourceAsStream("/$resourcePath")
                    ?: return ArtifactIntegrityBaseline()
            return stream.bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
        }

        public fun parse(text: String): ArtifactIntegrityBaseline {
            val known = mutableMapOf<Pair<String, String>, Set<String>>()
            text
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .forEach { line ->
                    val parts = line.split('|')
                    if (parts.size != 3) return@forEach
                    val language = parts[0].trim()
                    val kind = parts[1].trim()
                    val paths =
                        parts[2]
                            .split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toSet()
                    if (language.isNotEmpty() && kind.isNotEmpty() && paths.isNotEmpty()) {
                        known.merge(language to kind, paths) { first, second -> first + second }
                    }
                }
            return ArtifactIntegrityBaseline(known)
        }

        /** Render the exact resource text from measured [entries], deterministic. */
        public fun render(entries: List<ArtifactIntegrityEntry>): String =
            entries
                .groupBy { it.language to it.kind }
                .toSortedMap(compareBy({ it.first }, { it.second }))
                .entries
                .joinToString(separator = "\n", postfix = "\n") { (key, group) ->
                    val paths =
                        group
                            .map { it.path }
                            .distinct()
                            .sorted()
                            .joinToString(",")
                    "${key.first}|${key.second}|$paths"
                }
    }
}

/**
 * CHE-SITE-MODELS US-9d-2 — measures the **artifact** of every variant article of
 * a baked tree against its reference.
 *
 * The reference is the pivot: a variant article is compared only when it exists
 * (presence and convergence belong to the deployment contract). This is the
 * instrument a release gate needs: it measures what the reader receives, not the
 * work-state store.
 *
 * Pure domain over the filesystem: no Gradle, no LLM, no network.
 */
public object ArtifactIntegrityScanner {
    public fun scan(
        layout: VariantLayout,
        languages: List<String>,
        referenceLanguage: String,
        referenceContent: File = layout.referenceContent,
        content: (String) -> File = layout::content,
    ): List<ArtifactIntegrityEntry> {
        val referenceBlog = referenceContent.resolve(BLOG_DIR)
        if (!referenceBlog.isDirectory) return emptyList()

        val referenceArticles =
            referenceBlog
                .walkTopDown()
                .filter { it.isFile && it.extension == "adoc" }
                .associateBy { it.relativeTo(referenceBlog).path }

        return languages
            .filter { it != referenceLanguage }
            .flatMap { language ->
                val variantBlog = content(language).resolve(BLOG_DIR)
                if (!variantBlog.isDirectory) return@flatMap emptyList()

                referenceArticles.flatMap { (path, reference) ->
                    val variant = variantBlog.resolve(path)
                    if (!variant.isFile) return@flatMap emptyList()

                    ArtifactIntegrity
                        .inspect(reference.readText(), variant.readText(), language)
                        .map { ArtifactIntegrityEntry(language, path, it.kind) }
                }
            }
    }

    private const val BLOG_DIR = "blog"
}
