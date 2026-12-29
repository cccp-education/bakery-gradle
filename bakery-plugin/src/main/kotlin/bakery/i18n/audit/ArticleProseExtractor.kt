package bakery.i18n.audit

/**
 * CHE-I18N-QUALITY US-20 — the French *prose paragraphs* of an AsciiDoc article.
 *
 * The deployment contract's article rule compares a variant article to its
 * French source **byte for byte**. On the real corpus that rule is dead: the
 * workflow injects `:jbake-lang:` into every variant article and the delta
 * rewrites the frontmatter, so no variant is ever byte-identical to the
 * reference (measured 0/111 for every language). A variant that kept whole
 * French paragraphs — the "batch succeeded but did not converge" residue the
 * pilot reported — passes the file-level rule and ships as French.
 *
 * This extractor mirrors bakery.i18n.VisibleTextExtractor one level up: instead of the
 * text runs of a template, it yields the prose paragraphs of an article. Like
 * the template rule it is prose-aware (a paragraph must carry a French function
 * word) so a technology list (`Gradle SpringBoot React`) or a URL is never
 * reported; the contract then reports a paragraph only when the variant still
 * carries the reference paragraph verbatim.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object ArticleProseExtractor {
    /**
     * French function words. Mirrors bakery.i18n.VisibleTextExtractor; kept as an explicit
     * list so the extractor stays hermetic (no workspace-bom dependency).
     */
    private val FRENCH_MARKERS =
        setOf(
            "le",
            "la",
            "les",
            "des",
            "une",
            "dans",
            "pour",
            "avec",
            "sur",
            "est",
            "sont",
            "cette",
            "ces",
            "qui",
            "que",
            "aux",
            "par",
            "plus",
            "mais",
            "comme",
            "tout",
            "tous",
            "sans",
            "entre",
            "leur",
            "leurs",
            "nous",
            "vous",
            "votre",
            "vos",
            "notre",
            "nos",
            "au",
            "du",
            "ce",
            "et",
            "ou",
            "de",
            "un",
            "en",
            "il",
            "elle",
            "je",
            "tu",
            "mon",
            "ma",
            "mes",
            "son",
            "sa",
            "ses",
        )

    private val WORD = Regex("[\\p{L}]{2,}")

    /** Any whitespace run, collapsed for the line-break-insensitive prose search. */
    private val WHITESPACE = Regex("\\s+")

    /**
     * Delimiters of a literal block (source/listing/table/example/sidebar…).
     * A delimiter opens a block only right after a block attribute: `----` and
     * `====` are also setext heading underlines, and treating those as a block
     * would swallow the following prose for the rest of the file.
     */
    private val BLOCK_DELIMITER = Regex("""^([-.]{4,}|={4,}|\*{4,}|_{4,}|\+{4,}|\|={3,})\s*$""")

    /** AsciiDoc block macro (`image::…`, `include::…`) — never editorial prose. */
    private val BLOCK_MACRO = Regex("""^[A-Za-z][A-Za-z0-9_-]*::.*""")

    private const val MIN_TOKENS = 3

    /**
     * The paragraphs of [article] that carry French prose, in document order,
     * without duplicates. A paragraph is a maximal run of prose lines: a blank
     * line, a frontmatter attribute, a comment, a block attribute, a block title,
     * a table row or a block macro ends the current run.
     */
    public fun extract(article: String): List<String> {
        if (article.isEmpty()) return emptyList()

        val paragraphs = LinkedHashSet<String>()
        val buffer = StringBuilder()
        var openDelimiter: String? = null
        var blockAttributePending = false
        var inDiagram = false

        fun flush() {
            if (buffer.isEmpty()) return
            val paragraph = buffer.toString().trim()
            buffer.setLength(0)
            if (isFrenchProse(paragraph)) paragraphs.add(paragraph)
        }

        article.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            val delimiter = line.takeIf { BLOCK_DELIMITER.matches(it) }
            // The corpus carries hash-prefixed diagram markers (`## @enduml`).
            val marker = line.trimStart('#', ' ')

            // A diagram is bounded by its own start/end markers, even when the
            // article forgot the surrounding `----` delimiter (corpus article 0079).
            if (DIAGRAM_START.matches(marker)) {
                flush()
                inDiagram = true
                return@forEach
            }
            if (inDiagram) {
                if (DIAGRAM_END.matches(marker)) inDiagram = false
                return@forEach
            }

            if (delimiter != null) {
                when {
                    openDelimiter == null && blockAttributePending -> {
                        flush()
                        openDelimiter = delimiter
                    }
                    openDelimiter != null && closesBlock(delimiter, openDelimiter) -> openDelimiter = null
                    else -> flush()
                }
                blockAttributePending = false
            } else if (openDelimiter == null) {
                when {
                    isBlockAttribute(line) -> {
                        flush()
                        blockAttributePending = true
                    }
                    isBlockTitle(line) -> flush() // may sit between the attribute and the delimiter
                    isNonProseLine(line) -> {
                        flush()
                        blockAttributePending = false
                    }
                    else -> {
                        blockAttributePending = false
                        if (buffer.isNotEmpty()) buffer.append(' ')
                        buffer.append(line)
                    }
                }
            }
        }
        flush()

        return paragraphs.toList()
    }

    /** A block attribute line (`[source,…]`), even hash-prefixed as seen in the corpus. */
    private fun isBlockAttribute(line: String): Boolean = line.startsWith("[") || ATTR_WITH_HASHES.matches(line)

    /** A block title line: `.Title`, excluding a `..` list continuation. */
    private fun isBlockTitle(line: String): Boolean = line.startsWith(".") && !line.startsWith("..")

    /**
     * A closing delimiter repeats the opening marker at equal or greater length.
     * The marker is the run of leading punctuation (`----` → `-`, `|===` → `|=`),
     * so a table delimiter closes a table and a rule cannot close a listing.
     */
    private fun closesBlock(
        delimiter: String,
        opening: String,
    ): Boolean = delimiter.length >= opening.length && signature(delimiter) == signature(opening)

    private fun signature(delimiter: String): String = delimiter.takeWhile { it in MARKER_CHARS }.toSet().joinToString("")

    private val MARKER_CHARS = setOf('-', '.', '=', '*', '_', '+', '|')

    /**
     * A line that ends the current paragraph and is never prose itself:
     * frontmatter (`:attr:`), a comment (`//`), a block attribute (`[…]`), a
     * block title (`.…`), a table row (`|…`), a block macro (`image::…`) or an
     * anchor (`[[id]]`).
     */
    private fun isNonProseLine(line: String): Boolean =
        line.isBlank() ||
            line.startsWith(":") ||
            line.startsWith("//") ||
            line.startsWith("[") ||
            line.startsWith(".") ||
            line.startsWith("|") ||
            HEADING.matches(line) ||
            line.startsWith("*") ||
            line.startsWith("<") ||
            BLOCK_MACRO.matches(line)

    /** An AsciiDoc heading: one or more `=` followed by a space and the title. */
    private val HEADING = Regex("""^=+\s.*""")

    /** A hash-prefixed block attribute: `## [source,plantuml]` (seen in the corpus). */
    private val ATTR_WITH_HASHES = Regex("""^#+\s*\[.*]""")

    /**
     * Start/end markers of an embedded PlantUML (or similar) diagram. The corpus
     * carries hash-prefixed markers too (`## @enduml`, article 0079) — a leading
     * `#` is stripped before the check.
     */
    private val DIAGRAM_START = Regex("""^@start\w+""")
    private val DIAGRAM_END = Regex("""^@end\w+""")

    /**
     * The reference paragraphs [variant] still carries verbatim.
     *
     * The paragraph is a run of prose lines joined by a space, while the variant
     * may keep the same text on separate lines (a hard break `+`): a byte search
     * for the joined paragraph misses it. The search is therefore
     * whitespace-insensitive — a wrapped paragraph and its line-broken copy are
     * the same prose (dogfooding S-073: `vi/2019/0003` stayed French while the
     * reopener reported 84 other articles).
     */
    public fun carriedParagraphs(
        reference: String,
        variant: String,
    ): List<String> {
        val paragraphs = extract(reference)
        if (paragraphs.isEmpty()) return emptyList()
        val normalizedVariant = collapseWhitespace(variant)
        return paragraphs.filter { it in variant || collapseWhitespace(it) in normalizedVariant }
    }

    private fun collapseWhitespace(text: String): String = text.replace(WHITESPACE, " ").trim()

    /**
     * A paragraph is French prose when it is a real phrase (three
     * whitespace-separated tokens at least) carrying a French function word.
     * Mirrors bakery.i18n.VisibleTextExtractor.isFrenchProse so article and template rules
     * agree on what a French segment means.
     */
    public fun isFrenchProse(text: String): Boolean {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < MIN_TOKENS) return false
        return tokens.any { token ->
            WORD.findAll(token).any { it.value.lowercase() in FRENCH_MARKERS }
        }
    }
}
