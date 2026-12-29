package bakery.i18n.chrome

/**
 * CHE-SITE-MODELS US-9d-2 — reads the chrome **slot table** of a surface from a
 * quoted-TSV classpath resource, so the structural anchors leave the Kotlin
 * source and become reviewable data (the values stay in the site; only the
 * loader is code).
 *
 * Format — one slot per line, `name<TAB>anchor-regex`, `#` for comments:
 *
 * ```
 * # name	anchor
 * publishedOn	th:text="'([^']+)'\s*\+\s*\$\{#dates\.format
 * relatedArticles	<h2 class="h4 mb-3">([^<]+)</h2>
 * ```
 *
 * The anchor's group 1 is the label, found by **structure** (never by the label
 * value), so a commented-out twin is never touched and a converged chrome stays
 * byte-identical (Ink Economy Law). The resource path is site data: the caller
 * passes `i18n/interface-slots.tsv` (or any path) and the loader never assumes a
 * directory.
 *
 * Pure function: classpath resource in, `name -> anchor` out. No Gradle, no I/O
 * beyond the resource stream, no LLM.
 */
public object ChromeSlotCatalog {
    public fun load(resourcePath: String): List<Pair<String, Regex>> {
        val stream =
            ChromeSlotCatalog::class.java.getResourceAsStream("/$resourcePath")
                ?: error("Missing chrome slot resource: $resourcePath")
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parse(text, resourcePath)
    }

    public fun parse(
        text: String,
        source: String = "chrome slots",
    ): List<Pair<String, Regex>> {
        val slots = mutableListOf<Pair<String, Regex>>()
        val names = mutableSetOf<String>()

        text
            .lineSequence()
            .forEachIndexed { index, raw ->
                val line = raw.trimEnd('\r')
                if (line.isBlank() || line.trimStart().startsWith("#")) return@forEachIndexed

                val separator = line.indexOf('\t')
                require(separator > 0) {
                    "$source:${index + 1}: expected 'name<TAB>anchor', got: $line"
                }
                val name = line.substring(0, separator).trim()
                val anchor = line.substring(separator + 1).trim()
                require(name.isNotEmpty()) { "$source:${index + 1}: the slot name is empty" }
                require(anchor.isNotEmpty()) { "$source:${index + 1}: the anchor of '$name' is empty" }
                require(names.add(name)) { "$source:${index + 1}: duplicate slot '$name'" }
                val regex =
                    runCatching { Regex(anchor) }
                        .getOrElse {
                            throw IllegalArgumentException(
                                "$source:${index + 1}: invalid anchor for '$name': ${it.message}",
                                it,
                            )
                        }
                slots += name to regex
            }

        require(slots.isNotEmpty()) { "$source: no slot declared" }
        return slots
    }
}
