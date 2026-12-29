package bakery.site.appearance

import bakery.i18n.chrome.ChromeRewrite
import bakery.i18n.chrome.ChromeSlotCatalog
import bakery.i18n.shared.LabelCatalogReader
import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * SS-7-6 — the **read-only** chrome-surface audit: every declared surface
 * (`site.model.yml` `appearance.chromeSurfaces`) must already carry the native
 * label of each language in every slot. A pending slot is a translation gap.
 *
 * Same data, same mechanics as `AppearanceApplier.chromeSurfaces`, but it never
 * writes: it runs `ChromeRewrite` in memory and reports the slots it would
 * change. The site's six near-identical `*ChromeContract`/`*ChromeApplier`
 * become one data declaration.
 */
public object ChromeSurfaceAudit {
    public data class Violation(
        val language: String,
        val path: String,
        val slot: String,
    )

    public fun audit(
        layout: VariantLayout,
        languages: List<String>,
        defaultLanguage: String,
        reportRoot: File,
        labelsRoot: File,
        surfaces: List<ChromeSurfaceSpec>,
    ): List<Violation> {
        val violations = mutableListOf<Violation>()

        surfaces.forEach { surface ->
            val slots = ChromeSlotCatalog.parse(labelsRoot.resolve(surface.slots).readText(Charsets.UTF_8), surface.slots)
            val labels = LabelCatalogReader.read(labelsRoot.resolve(surface.labels))

            languages.forEach { language ->
                if (language == defaultLanguage && !surface.includeReference) return@forEach
                val dir =
                    if (language == defaultLanguage) {
                        layout.referenceTemplates
                    } else {
                        layout.templates(language)
                    }
                if (!dir.exists()) return@forEach

                surface.templates.forEach { template ->
                    val file = dir.resolve(template)
                    if (!file.isFile) return@forEach

                    val values =
                        labels[language]
                            ?: error(
                                "Missing chrome label row for language '$language' " +
                                    "in ${surface.labels} (surface '${surface.name}')",
                            )
                    val rewritten =
                        ChromeRewrite.apply(file.readText(Charsets.UTF_8), slots) { name ->
                            values[name]
                                ?: error(
                                    "Missing chrome label '$name' for language '$language' " +
                                        "in ${surface.labels} (surface '${surface.name}')",
                                )
                        }
                    rewritten.changedSlots.forEach { slot ->
                        violations += Violation(language, file.toRelativeString(reportRoot), slot)
                    }
                }
            }
        }

        return violations
    }
}
