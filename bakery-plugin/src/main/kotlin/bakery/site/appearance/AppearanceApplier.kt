package bakery.site.appearance

import bakery.i18n.chrome.ChromeRewrite
import bakery.i18n.chrome.ChromeSlotCatalog
import bakery.i18n.chrome.ChromeTreeApplier
import bakery.i18n.repair.HeaderChromeRepair
import bakery.i18n.shared.LabelCatalogReader
import bakery.i18n.variant.VariantLayout
import bakery.langswitch.LangSwitchBlockInjector
import bakery.langswitch.LangSwitchOption
import bakery.langswitch.LangSwitchReachability
import bakery.langswitch.LangSwitchTreeApplier
import bakery.search.PagefindScope
import bakery.search.PagefindScopeRule
import bakery.search.SearchTreeApplier
import bakery.search.SearchWiring
import bakery.seo.HreflangArtifact
import bakery.seo.HreflangBlockInjector
import bakery.seo.HreflangTreeApplier
import bakery.seo.RobotsTxt
import bakery.seo.SitemapDocument
import java.io.File

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the appearance passes one site run can enable.
 */
public enum class AppearanceStep(
    public val wire: String,
) {
    CONTACT_LEGEND("contactLegend"),
    PAGEFIND_SCOPE("pagefindScope"),
    SEARCH_WIRING("searchWiring"),
    HREFLANG("hreflang"),
    SEO("seo"),
    LANG_SWITCH("langSwitch"),
    HEADER_CHROME("headerChrome"),
    CHROME_SURFACES("chromeSurfaces"),
}

/**
 * The outcome of one appearance pass: tree-relative paths rewritten, already up to
 * date, and languages skipped (a variant directory or a template that does not
 * exist — a partial corpus is never filled in).
 */
public data class AppearanceStepReport(
    val step: AppearanceStep,
    val changed: List<String>,
    val unchanged: List<String>,
    val skipped: List<String>,
) {
    val inspected: List<String> get() = changed + unchanged

    /** Ink Economy: a converged pass rewrote nothing. */
    val isNoOp: Boolean get() = changed.isEmpty()
}

/**
 * The outcome of a full appearance run, one [AppearanceStepReport] per declared
 * pass.
 */
public data class AppearanceReport(
    val steps: List<AppearanceStepReport>,
) {
    public fun step(step: AppearanceStep): AppearanceStepReport? = steps.firstOrNull { it.step == step }

    val changed: Int get() = steps.sumOf { it.changed.size }
    val unchanged: Int get() = steps.sumOf { it.unchanged.size }
    val skipped: Int get() = steps.sumOf { it.skipped.size }

    val isNoOp: Boolean get() = steps.all { it.isNoOp }
}

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the appearance pipeline: applies the declared
 * passes of an [AppearanceSpec] to a baked site tree, reusing bakery's existing
 * mechanics ([ChromeTreeApplier], [SearchTreeApplier], [HreflangTreeApplier],
 * [LangSwitchTreeApplier], [PagefindScope], [SearchWiring], [HeaderChromeRepair]).
 *
 * The engine owns no site HTML: every anchor, marker, template list, catalog and
 * slot comes from the spec (data). The traversal rules are shared, so the site's
 * fourteen appliers become one data declaration with no appearance drift.
 *
 * Ink Economy Law: every mechanic is idempotent, so a second run over a converged
 * tree is a byte-identical no-op.
 *
 * This is the DDD application layer: pure orchestration over the shared mechanics,
 * with a thin filesystem boundary (writes happen inside the shared appliers).
 */
public class AppearanceApplier(
    private val layout: VariantLayout,
    /** Root the report paths are relative to. */
    private val siteRoot: File,
    /** The languages the site ships (reference included). */
    private val languages: List<String>,
    private val defaultLanguage: String,
    /** Project-relative directory holding the quoted-TSV label catalogs. */
    private val labelsRoot: File,
) {
    init {
        require(languages.isNotEmpty()) { "languages must not be empty" }
        require(defaultLanguage in languages) {
            "defaultLanguage '$defaultLanguage' must be one of the languages $languages"
        }
    }

    public fun apply(spec: AppearanceSpec): AppearanceReport {
        val steps =
            buildList {
                spec.contactLegend?.let { add(contactLegend(it)) }
                spec.pagefindScope?.let { add(pagefindScope(it)) }
                spec.searchWiring?.let { add(searchWiring(it)) }
                spec.hreflang?.let { add(hreflang(it)) }
                spec.seo?.let { add(seo(it)) }
                spec.langSwitch?.let { add(langSwitch(it)) }
                spec.headerChrome?.let { add(headerChrome(it)) }
                if (spec.chromeSurfaces.isNotEmpty()) add(chromeSurfaces(spec.chromeSurfaces))
            }
        return AppearanceReport(steps)
    }

    private fun contactLegend(spec: ContactLegendSpec): AppearanceStepReport {
        val catalog = LabelCatalogReader.read(labelsRoot.resolve(spec.catalog))
        val titles =
            languages.associateWith { code ->
                catalog[code]?.get(spec.slot)
                    ?: error("Missing contact legend slot '${spec.slot}' for language '$code' in ${spec.catalog}")
            }

        val report =
            ChromeTreeApplier(
                layout = layout,
                defaultLanguage = defaultLanguage,
                reportRoot = siteRoot,
                skipWhenTemplateMissing = true,
            ).apply(languages = languages, templates = listOf(spec.template)) { template, language ->
                ContactFormLegend.apply(template, titles.getValue(language)).output
            }

        return AppearanceStepReport(AppearanceStep.CONTACT_LEGEND, report.changed, report.unchanged, report.skipped)
    }

    private fun pagefindScope(spec: PagefindScopeSpec): AppearanceStepReport {
        val rules = spec.rules.map { PagefindScopeRule(it.name, Regex(it.anchor), it.attribute) }

        val report =
            SearchTreeApplier(layout = layout, reportRoot = siteRoot)
                .apply(templates = spec.templates) { _, _, text -> PagefindScope.apply(text, rules).output }

        return AppearanceStepReport(AppearanceStep.PAGEFIND_SCOPE, report.changed, report.unchanged, emptyList())
    }

    private fun searchWiring(spec: SearchWiringSpec): AppearanceStepReport {
        val footers = spec.footerTemplates.toSet()

        val report =
            SearchTreeApplier(layout = layout, reportRoot = siteRoot)
                .apply(templates = spec.templates) { name, language, text ->
                    if (name in footers) {
                        SearchWiring.applyFooter(text).output
                    } else {
                        val prefix = if (language == null) "" else spec.variantBundlePrefix
                        SearchWiring.apply(text, prefix, spec.resultsContainer).output
                    }
                }

        return AppearanceStepReport(AppearanceStep.SEARCH_WIRING, report.changed, report.unchanged, emptyList())
    }

    private fun hreflang(spec: HreflangSpec): AppearanceStepReport {
        val report =
            HreflangTreeApplier(
                layout = layout,
                languages = languages,
                defaultLanguage = defaultLanguage,
                reportRoot = siteRoot,
            ).apply(
                listOf(
                    HreflangArtifact(spec.template) { before, language ->
                        HreflangBlockInjector.inject(
                            header = before,
                            language = language,
                            languages = languages,
                            defaultLanguage = defaultLanguage,
                            alternateGuardExpression = spec.guardExpression,
                        )
                    },
                ),
            )

        return AppearanceStepReport(AppearanceStep.HREFLANG, report.changed, report.unchanged, report.skipped)
    }

    private fun seo(spec: SeoSpec): AppearanceStepReport {
        val report =
            HreflangTreeApplier(
                layout = layout,
                languages = languages,
                defaultLanguage = defaultLanguage,
                reportRoot = siteRoot,
            ).apply(
                listOf(
                    HreflangArtifact(spec.sitemapTemplate) { _, language ->
                        SitemapDocument.render(
                            language = language,
                            languages = languages,
                            defaultLanguage = defaultLanguage,
                            recordFilterExpression = spec.recordFilterExpression,
                        )
                    },
                    HreflangArtifact(spec.robotsPath) { _, _ ->
                        RobotsTxt.render(
                            siteHost = spec.host,
                            languages = languages,
                            defaultLanguage = defaultLanguage,
                        )
                    },
                ),
            )

        return AppearanceStepReport(AppearanceStep.SEO, report.changed, report.unchanged, report.skipped)
    }

    private fun langSwitch(spec: LangSwitchSpec): AppearanceStepReport {
        val catalog = LabelCatalogReader.read(labelsRoot.resolve(spec.catalog))
        val options =
            languages.map { code ->
                val slots = catalog[code] ?: error("Missing language menu catalog row for '$code' in ${spec.catalog}")
                LangSwitchOption(
                    code = code,
                    nativeName = slots.required("nativeName", spec.catalog, code),
                    flag = slots.required("flag", spec.catalog, code),
                    switcherLabel = slots.required("switcherLabel", spec.catalog, code),
                )
            }
        val offered = LangSwitchReachability.offered(layout, languages, defaultLanguage)

        val report =
            LangSwitchTreeApplier(
                options = options,
                defaultLanguage = defaultLanguage,
                offeredLanguages = offered,
                injector = LangSwitchBlockInjector(spec.startMarker, spec.endMarker),
            ).apply(layout.bakeRoot)

        return AppearanceStepReport(AppearanceStep.LANG_SWITCH, report.changed, report.unchanged, report.skipped)
    }

    private fun headerChrome(spec: HeaderChromeSpec): AppearanceStepReport {
        val descriptions = LabelCatalogReader.read(labelsRoot.resolve(spec.descriptionCatalog))
        val homes = LabelCatalogReader.read(labelsRoot.resolve(spec.homeCatalog))
        val heroCards = LabelCatalogReader.read(labelsRoot.resolve(spec.heroCardCatalog))
        val repair = HeaderChromeRepair(spec.markers)

        val report =
            ChromeTreeApplier(
                layout = layout,
                defaultLanguage = defaultLanguage,
                reportRoot = siteRoot,
                includeReference = false,
            ).apply(
                languages = languages,
                templates = spec.templates,
            ) { template, language ->
                val description = descriptions.slot(language, spec.descriptionSlot, spec.descriptionCatalog)
                val homeLabel = homes.slot(language, spec.homeSlot, spec.homeCatalog)
                val heroCardTitle = heroCards.slot(language, spec.heroCardSlot, spec.heroCardCatalog)
                repair.repair(template, language, description, homeLabel, heroCardTitle).output
            }

        return AppearanceStepReport(AppearanceStep.HEADER_CHROME, report.changed, report.unchanged, report.skipped)
    }

    private fun chromeSurfaces(specs: List<ChromeSurfaceSpec>): AppearanceStepReport {
        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        specs.forEach { surface ->
            val slotsText = labelsRoot.resolve(surface.slots).readText(Charsets.UTF_8)
            val slots = ChromeSlotCatalog.parse(slotsText, surface.slots)
            val labels = LabelCatalogReader.read(labelsRoot.resolve(surface.labels))

            val report =
                ChromeTreeApplier(
                    layout = layout,
                    defaultLanguage = defaultLanguage,
                    reportRoot = siteRoot,
                    includeReference = surface.includeReference,
                    skipWhenTemplateMissing = surface.skipWhenTemplateMissing,
                ).apply(languages = languages, templates = surface.templates) { template, language ->
                    val values =
                        labels[language]
                            ?: error(
                                "Missing chrome label row for language '$language' " +
                                    "in ${surface.labels} (surface '${surface.name}')",
                            )
                    val rewritten =
                        ChromeRewrite.apply(template, slots) { name ->
                            values[name]
                                ?: error(
                                    "Missing chrome label '$name' for language '$language' " +
                                        "in ${surface.labels} (surface '${surface.name}')",
                                )
                        }
                    rewritten.output
                }

            changed += report.changed
            unchanged += report.unchanged
            skipped += report.skipped
        }

        return AppearanceStepReport(AppearanceStep.CHROME_SURFACES, changed, unchanged, skipped)
    }
}

private fun Map<String, String>.required(
    slot: String,
    catalog: String,
    code: String,
): String = this[slot] ?: error("Missing slot '$slot' for language '$code' in $catalog")

private fun Map<String, Map<String, String>>.slot(
    code: String,
    slot: String,
    catalog: String,
): String = this[code]?.get(slot) ?: error("Missing slot '$slot' for language '$code' in $catalog")
