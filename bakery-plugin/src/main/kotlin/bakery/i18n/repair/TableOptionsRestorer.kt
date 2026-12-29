package bakery.i18n.repair

/**
 * CHE-I18N-OUTPUT P0.3 follow-up — restores the table attributes the translator
 * dropped.
 *
 * The artifact gate measures 306 variant articles whose reference carries
 * `options="header"` (sometimes combined with `cols="…"`) while the translated
 * table lost the attribute line. The model never rewrites a table attribute, so
 * the loss is systematic and deterministic. Re-translating would burn the
 * metered budget for a finite dataset (Ink Economy Law); this object repairs the
 * text by comparing the tables **by index** with the French reference.
 *
 * The transform is **line-aware on purpose**: the detector
 * (the artifact gate) counts literal `options="header"`
 * occurrences after masking fenced code, so the repair scans the same way. It
 * never enters a listing/literal/passthrough fence, a `////` block comment, a
 * `//` line comment or an HTML comment — a table sample in documentation is
 * never a table.
 *
 * Safety contract:
 *
 *  - attributes are copied from the reference only (`options="header"`, and the
 *    reference `cols` when it was lost too); nothing is invented;
 *  - a variant whose table count differs from the reference is **left
 *    byte-identical** and reported as divergent (`divergent = true`): structural
 *    divergence is not this repair;
 *  - a variant that already carries the attribute is byte-identical, so a second
 *    pass is a strict no-op.
 *
 * Pure value object: no I/O, no Gradle, no LLM.
 */
public object TableOptionsRestorer {
    /** The restored text and whether the article diverged structurally. */
    public data class Restoration(
        val text: String,
        val divergent: Boolean,
    )

    /**
     * Restore the reference table attributes onto [variant], table by table.
     * Returns the input untouched when no reference table lost an attribute.
     */
    public fun restore(
        reference: String,
        variant: String,
    ): Restoration {
        if (variant.isEmpty()) return Restoration(variant, divergent = false)

        val referenceTables = tables(reference)
        if (referenceTables.none { it.headerOption }) return Restoration(variant, divergent = false)

        val variantTables = tables(variant)
        if (variantTables.size != referenceTables.size) {
            return Restoration(variant, divergent = true)
        }

        val lines = variant.lines().toMutableList()
        val edits =
            referenceTables.indices
                .mapNotNull { index ->
                    val source = referenceTables[index]
                    val target = variantTables[index]
                    val addHeader = source.headerOption && !target.headerOption
                    // `cols` is restored only on a table whose header option is
                    // being restored: the measured defect is the header, the
                    // column specs travel with it (never a drive-by rewrite).
                    val addCols = addHeader && source.cols != null && target.cols == null
                    if (!addHeader && !addCols) return@mapNotNull null
                    TableEdit(target, addCols = if (addCols) source.cols else null, addHeader = addHeader)
                }.sortedByDescending { it.table.openIndex }

        edits.forEach { edit ->
            val attributeIndex = edit.table.attributeIndex
            if (attributeIndex != null) {
                lines[attributeIndex] = merge(lines[attributeIndex], edit)
            } else {
                lines.add(edit.table.openIndex, render(edit))
            }
        }

        return Restoration(lines.joinToString("\n"), divergent = false)
    }

    private data class Table(
        val openIndex: Int,
        val attributeIndex: Int?,
        val cols: String?,
        val headerOption: Boolean,
    )

    private data class TableEdit(
        val table: Table,
        val addCols: String?,
        val addHeader: Boolean,
    )

    /**
     * Locate the `|===` tables of [text] and the attribute line directly above
     * each opening delimiter, skipping code fences and comments exactly like the
     * artifact detector.
     */
    private fun tables(text: String): List<Table> {
        val lines = text.lines()
        val visible = visibleLines(lines)
        val tables = mutableListOf<Table>()
        var insideTable = false

        lines.forEachIndexed { index, line ->
            if (!visible[index] || !line.startsWith(TABLE_DELIMITER)) return@forEachIndexed
            if (!insideTable) {
                val attributeIndex =
                    (index - 1).takeIf { previous ->
                        previous >= 0 && visible[previous] && isAttributeLine(lines[previous])
                    }
                val attribute = attributeIndex?.let { lines[it] }.orEmpty()
                tables +=
                    Table(
                        openIndex = index,
                        attributeIndex = attributeIndex,
                        cols = colsOf(attribute),
                        headerOption = hasHeaderOption(attribute),
                    )
                insideTable = true
            } else {
                insideTable = false
            }
        }
        return tables
    }

    /**
     * A line is structurally visible when it is not inside a listing, literal,
     * passthrough or Markdown fence, nor a block/line/HTML comment.
     */
    private fun visibleLines(lines: List<String>): List<Boolean> {
        val visible = MutableList(lines.size) { true }
        var fence: Char? = null
        var blockComment = false
        var htmlComment = false

        lines.forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            val currentFence = fence
            if (currentFence != null) {
                visible[index] = false
                if (closesFence(trimmed, currentFence)) fence = null
                return@forEachIndexed
            }
            if (blockComment) {
                visible[index] = false
                if (trimmed.startsWith(BLOCK_COMMENT)) blockComment = false
                return@forEachIndexed
            }
            if (htmlComment) {
                visible[index] = false
                if (trimmed.contains(HTML_COMMENT_END)) htmlComment = false
                return@forEachIndexed
            }
            if (trimmed.startsWith(BLOCK_COMMENT)) {
                visible[index] = false
                blockComment = true
                return@forEachIndexed
            }
            if (trimmed.startsWith(LINE_COMMENT)) {
                visible[index] = false
                return@forEachIndexed
            }
            if (trimmed.startsWith(HTML_COMMENT_START)) {
                visible[index] = false
                if (!trimmed.contains(HTML_COMMENT_END)) htmlComment = true
                return@forEachIndexed
            }
            if (trimmed.startsWith(MARKDOWN_FENCE)) {
                visible[index] = false
                fence = MARKDOWN_FENCE_CHAR
                return@forEachIndexed
            }
            val delimiter = fenceDelimiter(trimmed)
            if (delimiter != null) {
                visible[index] = false
                fence = delimiter
                return@forEachIndexed
            }
            visible[index] = true
        }
        return visible
    }

    private fun closesFence(
        trimmed: String,
        fence: Char,
    ): Boolean =
        if (fence == MARKDOWN_FENCE_CHAR) {
            trimmed.startsWith(MARKDOWN_FENCE)
        } else {
            fenceDelimiter(trimmed) == fence
        }

    /** The fence character of a listing/literal/passthrough delimiter, if any. */
    private fun fenceDelimiter(line: String): Char? {
        if (line.length < 4) return null
        val first = line.first()
        if (first != '-' && first != '.' && first != '+') return null
        return if (line.all { it == first }) first else null
    }

    private fun isAttributeLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.startsWith("[") && trimmed.endsWith("]")
    }

    private fun hasHeaderOption(attribute: String): Boolean = HEADER_OPTION.containsMatchIn(attribute)

    private fun colsOf(attribute: String): String? = COLS.find(attribute)?.groupValues?.get(1)

    private fun merge(
        line: String,
        edit: TableEdit,
    ): String {
        val indent = line.takeWhile { it.isWhitespace() }
        val trimmed = line.trim()
        val inner = trimmed.removePrefix("[").removeSuffix("]")
        val tokens = splitAttributes(inner).toMutableList()

        if (edit.addCols != null && tokens.none { isCols(it) }) {
            tokens.add(0, "cols=\"${edit.addCols}\"")
        }
        if (edit.addHeader && tokens.none { isHeader(it) }) {
            tokens.add("options=\"header\"")
        }
        return indent + "[" + tokens.joinToString(", ") + "]"
    }

    private fun render(edit: TableEdit): String {
        val tokens = mutableListOf<String>()
        if (edit.addCols != null) tokens += "cols=\"${edit.addCols}\""
        if (edit.addHeader) tokens += "options=\"header\""
        return "[" + tokens.joinToString(", ") + "]"
    }

    /** Split an AsciiDoc attribute list on top-level commas (quotes respected). */
    private fun splitAttributes(inner: String): List<String> {
        if (inner.isBlank()) return emptyList()
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        inner.forEach { character ->
            when {
                character == '"' -> {
                    quoted = !quoted
                    current.append(character)
                }
                character == ',' && !quoted -> {
                    tokens += current.toString().trim()
                    current.clear()
                }
                else -> current.append(character)
            }
        }
        if (current.isNotBlank()) tokens += current.toString().trim()
        return tokens.filter { it.isNotEmpty() }
    }

    private fun isCols(token: String): Boolean = token.trim().startsWith("cols=")

    private fun isHeader(token: String): Boolean = HEADER_OPTION.containsMatchIn(token)

    private const val TABLE_DELIMITER = "|==="
    private const val BLOCK_COMMENT = "////"
    private const val LINE_COMMENT = "//"
    private const val HTML_COMMENT_START = "<!--"
    private const val HTML_COMMENT_END = "-->"
    private const val MARKDOWN_FENCE = "```"
    private const val MARKDOWN_FENCE_CHAR = '`'

    private val HEADER_OPTION = Regex("""options\s*=\s*"header"""")
    private val COLS = Regex("""cols\s*=\s*"([^"]*)"""")
}
