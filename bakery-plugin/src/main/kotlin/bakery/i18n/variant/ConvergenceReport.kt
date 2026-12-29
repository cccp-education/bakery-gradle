package bakery.i18n.variant

import bakery.i18n.variant.reopen.BrokenDiagramReopener

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 3) — the convergence state of one language,
 * as a pure value.
 *
 * @property pendingBlocks block-checksum entries still `PENDING` (re-translation
 *   owed: a failed/last diagram block or a prose block).
 * @property pendingFiles articles holding at least one `PENDING` block.
 * @property brokenDiagramFiles variant articles whose `[plantuml]` label is broken.
 */
public data class LanguageConvergence(
    val language: String,
    val pendingBlocks: Int,
    val pendingFiles: Int,
    val brokenDiagramFiles: Int,
) {
    val converged: Boolean get() = pendingBlocks == 0 && brokenDiagramFiles == 0
}

/**
 * BKY-SITE-STRUCTURES / US-9g (partie 3) — aggregates the on-disk i18n work state
 * into a per-language convergence report, so the operator drives the batch from a
 * Gradle task (`reportConvergence`) instead of ad-hoc shell counts.
 *
 * Reads the block-checksum stores (`.bakery-block-checksums/`) through the shared
 * [VariantLayout] and the broken-diagram detector ([BrokenDiagramReopener]).
 * Pure-ish domain: I/O is limited to reading the work state; no Gradle, no LLM.
 */
public object ConvergenceReport {
    /** One [LanguageConvergence] per variant directory, language-sorted. */
    public fun of(
        layout: VariantLayout,
        referenceLanguage: String = "fr",
    ): List<LanguageConvergence> {
        if (!layout.i18nRoot.isDirectory) return emptyList()
        return layout.i18nRoot
            .listFiles { file -> file.isDirectory }
            .orEmpty()
            .map { it.name }
            .sorted()
            .map { language -> ofLanguage(layout, language, referenceLanguage) }
    }

    /** The convergence of a single [language]. */
    public fun ofLanguage(
        layout: VariantLayout,
        language: String,
        referenceLanguage: String = "fr",
    ): LanguageConvergence {
        val stores =
            layout
                .blockChecksums(language)
                .walkTopDown()
                .filter { it.isFile && it.name.endsWith(".checksums") }
                .toList()
        var pendingBlocks = 0
        var pendingFiles = 0
        stores.forEach { store ->
            val pending = store.readLines().count { it.endsWith(PENDING_SUFFIX) }
            if (pending > 0) {
                pendingBlocks += pending
                pendingFiles++
            }
        }
        return LanguageConvergence(
            language = language,
            pendingBlocks = pendingBlocks,
            pendingFiles = pendingFiles,
            brokenDiagramFiles = BrokenDiagramReopener(layout, referenceLanguage).scan(language).size,
        )
    }

    /** Deterministic AsciiDoc rendering (no timestamp); [siteName] titles the report. */
    public fun render(
        report: List<LanguageConvergence>,
        siteName: String = "site",
    ): String =
        buildString {
            appendLine("= Convergence i18n — $siteName")
            appendLine()
            appendLine("[cols=\"2,1,1,1,1\"]")
            appendLine("|===")
            appendLine("| Langue | Blocs PENDING | Fichiers PENDING | Diagrammes cassés | Convergé")
            report.forEach { row ->
                appendLine(
                    "| ${row.language} | ${row.pendingBlocks} | ${row.pendingFiles} | " +
                        "${row.brokenDiagramFiles} | ${if (row.converged) "OK" else "TO DO"}",
                )
            }
            appendLine("|===")
            appendLine()
            appendLine(
                "Total PENDING : ${report.sumOf { it.pendingBlocks }} ; " +
                    "langues convergées : ${report.count { it.converged }}/${report.size}",
            )
        }

    private const val PENDING_SUFFIX = ":PENDING"
}
