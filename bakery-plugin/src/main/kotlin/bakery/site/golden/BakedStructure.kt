package bakery.site.golden

import java.io.File
import java.security.MessageDigest

/** A structural parity defect between a golden bake and the current bake. */
enum class BakedStructureDefect { MISSING_PAGE, ADDED_PAGE, STRUCTURE_DRIFT }

/** One structural parity finding: `path` is relative to the bake root. */
data class BakedStructureFinding(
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
object BakedStructure {
    fun digest(html: String): String {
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
            val attrs = match.groupValues[3]
            skeleton.append(name)
            ID
                .find(attrs)
                ?.groupValues
                ?.get(1)
                ?.let { skeleton.append("#").append(it) }
            CLASS
                .find(attrs)
                ?.groupValues
                ?.get(1)
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotBlank() }
                ?.sorted()
                ?.forEach { skeleton.append(".").append(it) }
            DATA
                .findAll(attrs)
                .map { "${it.groupValues[1]}=${it.groupValues[2]}" }
                .sorted()
                .forEach { skeleton.append("[").append(it).append("]") }
            skeleton.append(";")
        }
        return sha256(skeleton.toString())
    }

    /** Relative path (with `/`) → structural digest, for every `.html` under [bakeDir]. */
    fun manifest(bakeDir: File): Map<String, String> {
        if (!bakeDir.isDirectory) return emptyMap()
        return bakeDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "html" }
            .associate { it.relativeTo(bakeDir).invariantSeparatorsPath to digest(it.readText()) }
    }

    /** Deterministic text manifest: one `path<TAB>digest` line per page, path-sorted. */
    fun render(manifest: Map<String, String>): String = manifest.toSortedMap().entries.joinToString("\n", postfix = "\n") { "${it.key}\t${it.value}" }

    fun parse(text: String): Map<String, String> =
        text
            .lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1).trim()
            }.toMap()

    fun compare(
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

    private val TAG = Regex("<(/?)([A-Za-z][A-Za-z0-9-]*)([^>]*)>")
    private val ID = Regex("""\bid\s*=\s*"([^"]*)"""")
    private val CLASS = Regex("""\bclass\s*=\s*"([^"]*)"""")
    private val DATA = Regex("""\b(data-[a-z0-9-]+)\s*=\s*"([^"]*)"""")
}
