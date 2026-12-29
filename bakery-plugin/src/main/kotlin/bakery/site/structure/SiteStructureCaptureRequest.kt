package bakery.site.structure

import java.io.File

/**
 * BKY-SITE-STRUCTURES SS-4 — input of [SiteStructureCapturer].
 *
 * [siteRoot] is the site directory (`site.yml` + `jbake/` + `maquette/`).
 * [typeOverrides] covers content whose type cannot be inferred from the file
 * name or the `template.<type>.file` mappings (e.g. `catalog/sample-offer` →
 * `offer`). [forbiddenTerms] is typically the private brand of the source site;
 * the captured model is scanned before being accepted.
 */
public data class SiteStructureCaptureRequest(
    val siteRoot: File,
    val mode: SiteStructureMode,
    val sourceLanguage: String = "fr",
    val languages: List<String> = emptyList(),
    val typeOverrides: Map<String, String> = emptyMap(),
    val forbiddenTerms: List<String> = emptyList(),
)

/**
 * BKY-SITE-STRUCTURES SS-4 — the capture verdict.
 *
 * [Captured] carries a validated, privacy-clean model and the human-readable
 * notes (e.g. "content bodies were not read"). [Rejected] carries accumulated
 * findings: a capture never returns a partial/unsafe model.
 */
public sealed interface SiteStructureCaptureResult {
    public data class Captured(
        val model: SiteStructureModel,
        val notes: List<String>,
    ) : SiteStructureCaptureResult

    public data class Rejected(
        val findings: List<String>,
        val notes: List<String> = emptyList(),
    ) : SiteStructureCaptureResult {
        init {
            require(findings.isNotEmpty()) { "Rejected must carry at least one finding" }
        }
    }
}
