package bakery.i18n.shared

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
 * Pure function: classpath resource in, `code -> slot -> value` out. No Gradle,
 * no I/O beyond the resource stream, no LLM.
 */
object LabelCatalogReader {
    fun read(resourcePath: String): Map<String, Map<String, String>> {
        val stream =
            LabelCatalogReader::class.java.getResourceAsStream("/$resourcePath")
                ?: error("Missing label catalog resource: $resourcePath")
        val lines = stream.bufferedReader(Charsets.UTF_8).use { it.readLines() }

        val header =
            lines.firstOrNull { it.startsWith("#") && it.length > 1 && !it[1].isWhitespace() }
                ?: error("Missing '#slot<TAB>…' header in $resourcePath")
        val slots = header.removePrefix("#").split('\t').map { it.trim() }
        require(slots.isNotEmpty() && slots.none { it.isEmpty() }) {
            "$resourcePath: the header must name at least one slot"
        }

        val result = LinkedHashMap<String, Map<String, String>>()
        lines
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEach { line ->
                val fields = line.split('\t')
                require(fields.size == slots.size + 1) {
                    "$resourcePath: expected ${slots.size} label(s) after the code, got ${fields.size - 1}: $line"
                }
                val code = fields.first().trim()
                require(code.length == 2 && code.all { it in 'a'..'z' }) {
                    "$resourcePath: '$code' is not a two-letter lowercase language code"
                }
                result[code] = slots.zip(fields.drop(1)).associate { (slot, raw) -> slot to unquote(raw) }
            }
        require(result.isNotEmpty()) { "$resourcePath: no label row" }
        return result
    }

    private fun unquote(raw: String): String {
        if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return raw.substring(1, raw.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        }
        return raw.trim()
    }
}
