package bakery.i18n.shared

import java.io.File

/**
 * CHE-SITE-MODELS US-9c — reads a native label catalog from a **quoted-TSV**
 * classpath resource, so the label data leaves the Kotlin source and becomes a
 * reviewable data file (the values stay in the site; only the loader is code).
 *
 * Format:
 * ```
 * #slotA<TAB>slotB<TAB>slotC
 * fr<TAB>"value A "<TAB>"value B"<TAB>"value C"
 * ```
 *
 * The values are **quoted** so a trailing space (a `'Published on '` prefix) is
 * explicit and never lost to an editor. A data line must carry exactly one code
 * plus one value per header slot; a malformed catalog fails fast.
 *
 * The resource path is site data: the caller passes `i18n/interface-labels.tsv`
 * (or any path) and the loader never assumes a directory.
 *
 * CHE-SITE-DATA-ONLY SS-7-4 — a **filesystem** overload reads the same quoted-TSV
 * from a data file, so a data-only site (no JVM classpath resources) can keep its
 * labels as reviewable data. Both arms share one parser, so the format can never
 * drift between a classpath bundle and a site tree.
 *
 * Pure function: resource/file in, `code -> slot -> value` out. No Gradle, no I/O
 * beyond the stream/file, no LLM.
 */
public object LabelCatalogReader {
    public fun read(resourcePath: String): Map<String, Map<String, String>> {
        val stream =
            LabelCatalogReader::class.java.getResourceAsStream("/$resourcePath")
                ?: error("Missing label catalog resource: $resourcePath")
        val lines = stream.bufferedReader(Charsets.UTF_8).use { it.readLines() }
        return parse(lines, resourcePath)
    }

    /**
     * Reads a quoted-TSV label catalog from a **site data file**. A missing or
     * malformed file fails fast: a label catalog is a contract, never a silently
     * empty map.
     */
    public fun read(file: File): Map<String, Map<String, String>> {
        require(file.isFile) { "Missing label catalog file: ${file.path}" }
        return parse(file.readLines(Charsets.UTF_8), file.path)
    }

    private fun parse(
        lines: List<String>,
        source: String,
    ): Map<String, Map<String, String>> {
        val header =
            lines.firstOrNull { it.startsWith("#") && it.length > 1 && !it[1].isWhitespace() }
                ?: error("Missing '#slot<TAB>…' header in $source")
        val slots = header.removePrefix("#").split('\t').map { it.trim() }
        require(slots.isNotEmpty() && slots.none { it.isEmpty() }) {
            "$source: the header must name at least one slot"
        }

        val result = LinkedHashMap<String, Map<String, String>>()
        lines
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEach { line ->
                val fields = line.split('\t')
                require(fields.size == slots.size + 1) {
                    "$source: expected ${slots.size} label(s) after the code, got ${fields.size - 1}: $line"
                }
                val code = fields.first().trim()
                require(code.length == 2 && code.all { it in 'a'..'z' }) {
                    "$source: '$code' is not a two-letter lowercase language code"
                }
                result[code] = slots.zip(fields.drop(1)).associate { (slot, raw) -> slot to unquote(raw) }
            }
        require(result.isNotEmpty()) { "$source: no label row" }
        return result
    }

    private fun unquote(raw: String): String {
        if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return raw.substring(1, raw.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        }
        return raw.trim()
    }
}
