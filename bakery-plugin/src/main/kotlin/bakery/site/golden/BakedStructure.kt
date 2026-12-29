package bakery.site.golden

import java.io.File
import java.security.MessageDigest

/** A structural parity defect between a golden bake and the current bake. */
public enum class BakedStructureDefect { MISSING_PAGE, ADDED_PAGE, STRUCTURE_DRIFT }

/** One structural parity finding: `path` is relative to the bake root. */
public data class BakedStructureFinding(
    val defect: BakedStructureDefect,
    val path: String,
)

/**
 * CHE-SITE-DATA-ONLY SS-7-2 — the **structural** parity harness of a baked site.
 *
 * Removing the site build (SS-7) must not change the appearance. This object
 * fingerprints a baked page by its **structure only** (tag names, `id`, `class`
 * tokens, `data-*` attributes), with every text node, script/style body and
 * comment removed — so prose and links may change while the roles and slots must
 * not. A manifest (relative path → digest) is deterministic and diffable.
 */
public object BakedStructure {
    public fun digest(html: String): String {
        val stripped =
            html
                .replace(Regex("(?s)<!--.*?-->"), "")
                .replace(Regex("(?s)<script\\b[^>]*>.*?</script>"), "")
                .replace(Regex("(?s)<style\\b[^>]*>.*?</style>"), "")
        val skeleton = StringBuilder()
        TAG.findAll(stripped).forEach { match ->
            val closing = match.groupValues[1] == "/"
            val name = match.groupValues[2].lowercase()
            if (closing) {
                skeleton.append("/").append(name).append(";")
                return@forEach
            }
            val attrs = parseAttributes(match.groupValues[3])
            skeleton.append(name)
            attrs["id"]?.takeIf { it.isNotEmpty() }?.let { skeleton.append("#").append(it) }
            attrs["class"]
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotBlank() }
                ?.sorted()
                ?.forEach { skeleton.append(".").append(it) }
            attrs.entries
                .filter { it.key.startsWith("data-") }
                .map { "${it.key}=${it.value}" }
                .sorted()
                .forEach { skeleton.append("[").append(it).append("]") }
            skeleton.append(";")
        }
        return sha256(skeleton.toString())
    }

    /**
     * Tolerant HTML attribute scanner: **double-quoted, single-quoted and unquoted**
     * values, plus boolean attributes (SS-7-2b, code-review). Quotes are honoured
     * inside a value; the golden corpus is double-quoted but a hand-written partial
     * may legitimately differ, and a silent blind spot in a parity gate is worse
     * than a few extra lines.
     */
    private fun parseAttributes(attrs: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var index = 0
        val length = attrs.length
        while (index < length) {
            while (index < length && attrs[index].isWhitespace()) index++
            val nameStart = index
            while (index < length && !attrs[index].isWhitespace() && attrs[index] != '=') index++
            if (index == nameStart) {
                index++
                continue
            }
            val name = attrs.substring(nameStart, index).lowercase()
            while (index < length && attrs[index].isWhitespace()) index++
            if (index < length && attrs[index] == '=') {
                index++
                while (index < length && attrs[index].isWhitespace()) index++
                val (value, next) = readValue(attrs, index)
                out[name] = value
                index = next
            } else {
                out[name] = ""
            }
        }
        return out
    }

    /** Reads one attribute value starting at [start]; returns the value and the next index. */
    private fun readValue(
        attrs: String,
        start: Int,
    ): Pair<String, Int> {
        val length = attrs.length
        if (start < length && (attrs[start] == '"' || attrs[start] == '\'')) {
            val quote = attrs[start]
            val valueStart = start + 1
            var index = valueStart
            while (index < length && attrs[index] != quote) index++
            val value = attrs.substring(valueStart, index)
            return value to (if (index < length) index + 1 else index)
        }
        var index = start
        while (index < length && !attrs[index].isWhitespace()) index++
        return attrs.substring(start, index) to index
    }

    /** Relative path (with `/`) → structural digest, for every `.html` under [bakeDir]. */
    public fun manifest(bakeDir: File): Map<String, String> {
        if (!bakeDir.isDirectory) return emptyMap()
        return bakeDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "html" }
            .associate { it.relativeTo(bakeDir).invariantSeparatorsPath to digest(it.readText()) }
    }

    /** Deterministic text manifest: one `path<TAB>digest` line per page, path-sorted. */
    public fun render(manifest: Map<String, String>): String = manifest.toSortedMap().entries.joinToString("\n", postfix = "\n") { "${it.key}\t${it.value}" }

    public fun parse(text: String): Map<String, String> =
        text
            .lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1).trim()
            }.toMap()

    public fun compare(
        golden: Map<String, String>,
        current: Map<String, String>,
    ): List<BakedStructureFinding> {
        val findings = mutableListOf<BakedStructureFinding>()
        golden.keys.sorted().forEach { path ->
            val currentDigest = current[path]
            when {
                currentDigest == null -> findings += BakedStructureFinding(BakedStructureDefect.MISSING_PAGE, path)
                currentDigest != golden[path] -> findings += BakedStructureFinding(BakedStructureDefect.STRUCTURE_DRIFT, path)
            }
        }
        current.keys.filterNot { it in golden }.sorted().forEach {
            findings += BakedStructureFinding(BakedStructureDefect.ADDED_PAGE, it)
        }
        return findings
    }

    private fun sha256(text: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * A start/end tag. The attribute run is a **linear** `[^>]*` (never a nested
     * quantifier): a tolerant alternation here made Java's regex engine overflow
     * the stack on the real 10k-page bake. Single/unquoted values are handled by
     * [parseAttributes]; a `>` inside a quoted value stays out of scope.
     */
    private val TAG = Regex("<(/?)([A-Za-z][A-Za-z0-9-]*)([^>]*)>")
}
