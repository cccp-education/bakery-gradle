package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityEntry

/**
 * SS-7-7 — the deterministic AsciiDoc report of the artifact-integrity
 * measurement.
 *
 * The report counts **defects of the published artifact** (lost macros,
 * duplicated sections, refusals, sentinels, wrong script), never blocks of a
 * work-state store. No timestamp, no absolute path: two runs on the same corpus
 * produce the same document (ink economy, diffable in CI).
 */
public object ArtifactIntegrityReport {
    public fun render(
        entries: List<ArtifactIntegrityEntry>,
        siteName: String,
    ): String {
        val byLanguage = entries.groupBy { it.language }.toSortedMap()
        val byKind = entries.groupingBy { it.kind }.eachCount().toSortedMap()

        val document = StringBuilder()
        document.appendLine("= Artifact integrity — $siteName")
        document.appendLine(":toc:")
        document.appendLine()
        document.appendLine("Measurement of the translated artifact against the reference language.")
        document.appendLine("A defect here is a deviation the reader receives, not a work-state block.")
        document.appendLine()
        document.appendLine("== Summary")
        document.appendLine()
        document.appendLine("Total defects: ${entries.size}")
        document.appendLine()
        document.appendLine("[cols=\"2,1,1\"]")
        document.appendLine("|===")
        document.appendLine("| Kind | Count | Owner")
        byKind.forEach { (kind, count) ->
            val owner =
                TranslationTreeAudit
                    .branchOf(kind)
                    .owner
                    .name
                    .lowercase()
            document.appendLine("| `$kind` | $count | $owner")
        }
        document.appendLine("|===")
        document.appendLine()
        document.appendLine("== Per language")
        document.appendLine()
        document.appendLine("[cols=\"1,1,2\"]")
        document.appendLine("|===")
        document.appendLine("| Language | Defects | Kinds")
        byLanguage.forEach { (language, languageEntries) ->
            val kinds =
                languageEntries
                    .groupingBy { it.kind }
                    .eachCount()
                    .toSortedMap()
                    .entries
                    .joinToString(", ") { "`${it.key}` ${it.value}" }
            document.appendLine("| $language | ${languageEntries.size} | $kinds")
        }
        document.appendLine("|===")
        document.appendLine()
        document.appendLine("== Detail")
        document.appendLine()
        byLanguage.forEach { (language, languageEntries) ->
            document.appendLine("=== $language")
            document.appendLine()
            languageEntries
                .sortedWith(compareBy({ it.kind }, { it.path }))
                .forEach { entry ->
                    document.appendLine("* `${entry.kind}` — `${entry.path}`")
                }
            document.appendLine()
        }
        return document.toString()
    }
}
