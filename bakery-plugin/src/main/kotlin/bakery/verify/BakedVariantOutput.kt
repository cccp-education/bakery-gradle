package bakery.verify

import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * SS-7-5 — the **baked output** contract of the variants (ported verbatim from the
 * cheroliv.com site).
 *
 * The source guard catches an empty title before the bake; this guard catches the
 * result: after `bakeVariants`, a page or an article that produced no HTML means
 * the deployment would publish a broken language (a `{lang}/blog.html` 404 or a
 * missing article). The expected set is derived from the reference `.adoc`
 * content tree — the same relative path with `.html` — so a new reference article
 * is automatically expected.
 *
 * Pure domain: path derivation + existence checks, no Gradle, no I/O beyond the
 * supplied directories. The caller owns the bake root and the language list.
 */
public object BakedVariantOutput {
    /** Never-deployed reference subtrees, mirrored from the translation pipeline. */
    private val EXCLUDE_PREFIXES = listOf("draft", ".well-known")

    /**
     * The HTML paths expected in a variant, relative to `{lang}/`, derived from
     * the reference `.adoc` tree (one `.html` per `.adoc`, drafts excluded).
     */
    public fun expectedPages(referenceContent: File): List<String> {
        if (!referenceContent.isDirectory) return emptyList()
        return referenceContent
            .walkTopDown()
            .filter { it.isFile && it.extension == "adoc" }
            // JBake never bakes a `:jbake-status: draft` article; the expected set
            // also excludes the `draft/` subtree.
            .filterNot { isDraft(it) }
            .map { it.relativeTo(referenceContent).path }
            .filterNot { isExcluded(it) }
            .map { it.removeSuffix(".adoc") + ".html" }
            .distinct()
            .sorted()
            .toList()
    }

    /**
     * The [expected] pages missing under `{bakeRoot}/{language}/`, sorted. An
     * empty list means the baked variant is complete.
     */
    public fun missing(
        bakeRoot: File,
        language: String,
        expected: List<String>,
    ): List<String> {
        val languageRoot = bakeRoot.resolve(language)
        return expected.filterNot { exists(languageRoot, it) }.sorted()
    }

    /**
     * A non-ASCII source path is baked under its **percent-encoded** name
     * (`répertoires` → `r%C3%A9pertoires`), so the literal check alone would
     * report one missing page per language.
     */
    private fun exists(
        languageRoot: File,
        relative: String,
    ): Boolean {
        if (languageRoot.resolve(relative).isFile) return true
        val encoded = relative.split('/').joinToString("/") { encodeSegment(it) }
        return languageRoot.resolve(encoded).isFile
    }

    private fun encodeSegment(segment: String): String = URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20")

    private fun isDraft(file: File): Boolean =
        file
            .readText()
            .lineSequence()
            .take(JBAKE_HEADER_LINES)
            .any { it.trim().matches(DRAFT_STATUS) }

    private fun isExcluded(relativePath: String): Boolean = EXCLUDE_PREFIXES.any { relativePath == it || relativePath.startsWith("$it/") }

    private val DRAFT_STATUS = Regex(""":jbake-status:\s*draft\s*""")

    private const val JBAKE_HEADER_LINES = 20
}
