package bakery.site.appearance

import bakery.i18n.chrome.ChromeSlotCatalog
import bakery.i18n.shared.LabelCatalogReader
import bakery.site.structure.SiteStructureModel
import java.io.File
import java.util.Properties

/**
 * CHE-SITE-DATA-ONLY SS-7-7 — the **data** acceptance of a declared appearance
 * pipeline.
 *
 * The applier enforces presence/slots while it rewrites (a missing catalog row
 * throws), but a data-only site also needs a read-only gate that names the defect
 * before a bake: a catalog missing a language, a blank native label, a slot table
 * that does not parse, a pagefind anchor that matches none of its templates, a
 * blank SEO host or header marker. The site owns the values; bakery owns the
 * invariants and their tests.
 *
 * Pure read-only domain over the site tree: no Gradle, no LLM.
 */
public object AppearanceDataAudit {
    public fun audit(
        model: SiteStructureModel,
        siteRoot: File,
    ): List<String> {
        val spec = model.appearance ?: return emptyList()
        val labelsRoot = siteRoot.resolve(spec.labelsRoot)
        if (!labelsRoot.isDirectory) {
            return listOf("appearance.labelsRoot: '${spec.labelsRoot}' is not a directory")
        }

        val findings = mutableListOf<String>()
        val languages = model.i18n.languages
        val catalogs = linkedMapOf<String, String>()

        spec.contactLegend?.let { catalogs["contactLegend"] = it.catalog }
        spec.langSwitch?.let { catalogs["langSwitch"] = it.catalog }
        spec.headerChrome?.let { chrome ->
            catalogs["headerChrome.description"] = chrome.descriptionCatalog
            catalogs["headerChrome.home"] = chrome.homeCatalog
            catalogs["headerChrome.heroCard"] = chrome.heroCardCatalog
            val markers = chrome.markers
            listOf(
                "brand" to markers.brand,
                "frenchBrand" to markers.frenchBrand,
                "frenchJobTitle" to markers.frenchJobTitle,
                "frenchDescription" to markers.frenchDescription,
                "frenchHomeLabel" to markers.frenchHomeLabel,
                "frenchLanguageCode" to markers.frenchLanguageCode,
            ).forEach { (name, value) ->
                if (value.isBlank()) findings += "appearance.headerChrome.markers.$name: must not be blank"
            }
            if (markers.frenchHints.isEmpty() || markers.frenchHints.any { it.isBlank() }) {
                findings += "appearance.headerChrome.markers.frenchHints: must list non-blank hints"
            }
        }
        spec.chromeSurfaces.forEach { surface ->
            catalogs["chromeSurfaces[${surface.name}].labels"] = surface.labels
            val slotsFile = labelsRoot.resolve(surface.slots)
            if (!slotsFile.isFile) {
                findings += "appearance.chromeSurfaces[${surface.name}].slots: missing '${surface.slots}'"
            } else {
                runCatching { ChromeSlotCatalog.parse(slotsFile.readText(Charsets.UTF_8), surface.slots) }
                    .onFailure { findings += "appearance.chromeSurfaces[${surface.name}].slots: ${it.message}" }
            }
        }
        spec.seo?.let { if (it.host.isBlank()) findings += "appearance.seo.host: must not be blank" }
        spec.pagefindScope?.let { findings += pagefindAnchorFindings(it, model, siteRoot) }

        catalogs.entries
            .groupBy { it.value }
            .forEach { (path, uses) ->
                findings += catalogFindings(path, uses.map { it.key }, labelsRoot, languages)
            }
        return findings
    }

    private fun catalogFindings(
        path: String,
        uses: List<String>,
        labelsRoot: File,
        languages: List<String>,
    ): List<String> {
        val file = labelsRoot.resolve(path)
        if (!file.isFile) {
            return uses.map { "appearance.$it: missing label catalog '$path'" }
        }
        val data =
            runCatching { LabelCatalogReader.read(file) }.getOrElse { error ->
                return uses.map { "appearance.$it: invalid label catalog '$path': ${error.message}" }
            }
        val findings = mutableListOf<String>()
        languages.filterNot { it in data }.forEach { code ->
            findings += "appearance.${uses.first()}: catalog '$path' is missing language '$code'"
        }
        data.forEach { (code, row) ->
            row.filterValues { it.isBlank() }.keys.forEach { slot ->
                findings += "appearance.${uses.first()}: blank label '$slot' for '$code' in '$path'"
            }
        }
        return findings
    }

    private fun pagefindAnchorFindings(
        scope: PagefindScopeSpec,
        model: SiteStructureModel,
        siteRoot: File,
    ): List<String> {
        val templates = siteRoot.resolve(model.structure.bakeRoot).resolve(model.structure.templates)
        return scope.rules.mapNotNull { rule ->
            val regex =
                runCatching { Regex(rule.anchor) }.getOrElse {
                    return@mapNotNull "appearance.pagefindScope[${rule.name}].anchor: invalid regex (${it.message})"
                }
            val matched =
                scope.templates.any { name ->
                    val file = templates.resolve(name)
                    file.isFile && regex.containsMatchIn(file.readText(Charsets.UTF_8))
                }
            if (matched) {
                null
            } else {
                "appearance.pagefindScope[${rule.name}].anchor: matches none of ${scope.templates}"
            }
        }
    }

    /** The native toc-title labels of the model languages, when declared. */
    public fun tocTitleLabelFindings(
        model: SiteStructureModel,
        siteRoot: File,
    ): List<String> {
        val path = model.structure.tocTitleLabels
        if (path.isBlank()) return emptyList()
        val file = siteRoot.resolve(path)
        if (!file.isFile) return listOf("structure.tocTitleLabels: missing '$path'")
        val properties =
            runCatching {
                Properties().apply { file.reader(Charsets.UTF_8).use { load(it) } }
            }.getOrElse { return listOf("structure.tocTitleLabels: invalid properties '$path': ${it.message}") }
        return model.i18n.languages.mapNotNull { code ->
            val value = properties.getProperty(code)?.trim().orEmpty()
            if (value.isEmpty()) "structure.tocTitleLabels: no non-blank title for '$code' in '$path'" else null
        }
    }
}
