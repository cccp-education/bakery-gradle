package bakery.site.appearance

import bakery.i18n.repair.HeaderChromeMarkers
import com.fasterxml.jackson.annotation.JsonInclude

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the **appearance pipeline** of a site, declared as
 * data in `site.model.yml`.
 *
 * The seven appearance passes a site used to run from its own Kotlin
 * (`injectLangSwitch`, `injectHreflang`, `applyInterfaceChrome`,
 * `applySearchWiring`, `applyContactFormLegend`, `applyPagefindScope`,
 * `repairHeaderChrome`) are mechanics that already live in bakery. This spec is
 * the *declaration*: which pass runs, on which templates, with which label
 * catalogs, slots, anchors and markers. A null sub-spec means the pass is not
 * declared and therefore never runs, so a site only enables what it uses.
 *
 * The label catalogs and their slots are **site data** (`labelsRoot`-relative
 * quoted-TSV); the anchors and markers are the site's markup conventions, kept in
 * the model so bakery never hardcodes one site's HTML.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public data class AppearanceSpec(
    /** Project-relative directory holding the quoted-TSV label catalogs. */
    val labelsRoot: String = "i18n",
    val contactLegend: ContactLegendSpec? = null,
    val pagefindScope: PagefindScopeSpec? = null,
    val searchWiring: SearchWiringSpec? = null,
    val hreflang: HreflangSpec? = null,
    val langSwitch: LangSwitchSpec? = null,
    val headerChrome: HeaderChromeSpec? = null,
    val chromeSurfaces: List<ChromeSurfaceSpec> = emptyList(),
    val seo: SeoSpec? = null,
)

/**
 * The two **canonical SEO artifacts** of a site: the `sitemap.thyme` document and
 * the `robots.txt` submission list. The `hreflang` pass owns the `<head>` block;
 * this pass owns the per-page sitemap and the robots file, so a site retires its
 * own SEO applier entirely. [host] is site data (`https://host/`); the optional
 * [recordFilterExpression] excludes non-indexable mirrors from the sitemap.
 */
public data class SeoSpec(
    val sitemapTemplate: String = "templates/sitemap.thyme",
    val robotsPath: String = "content/robots.txt",
    val host: String,
    val recordFilterExpression: String? = null,
)

/**
 * One native **chrome surface** (article, blog, contact, a home section, footer,
 * interface): a set of templates, a quoted-TSV slot table (`name<TAB>anchor`) and
 * a quoted-TSV label catalog (`code<TAB>slot…`). The anchors and labels are site
 * data; the rewrite itself is bakery's `ChromeRewrite` (structure-anchored,
 * idempotent). `includeReference`/`skipWhenTemplateMissing` reproduce the two
 * historical traversal policies (header-like = variants only; mono-template =
 * missing template is a skipped language).
 */
public data class ChromeSurfaceSpec(
    val name: String,
    val templates: List<String>,
    val slots: String,
    val labels: String,
    val includeReference: Boolean = true,
    val skipWhenTemplateMissing: Boolean = false,
)

/**
 * Adds a semantic `<legend>` to the contact form (accessibility, no JavaScript
 * required). One template, one catalog slot.
 */
public data class ContactLegendSpec(
    val template: String = "contact.thyme",
    val catalog: String = "contact-legend-labels.tsv",
    val slot: String = "title",
)

/**
 * Scopes what Pagefind indexes on a page: a structural anchor and the attribute
 * it must carry. Anchor patterns are regexes kept as site data.
 */
public data class PagefindScopeSpec(
    val templates: List<String> = emptyList(),
    val rules: List<PagefindAnchorSpec> = emptyList(),
)

public data class PagefindAnchorSpec(
    val name: String,
    val anchor: String,
    val attribute: String,
)

/**
 * Wires the headless Pagefind adapter into the search templates and the shared
 * footer script. A variant is mounted under `{lang}/`, so its bundle prefix
 * reaches the single shared `pagefind/` bundle.
 */
public data class SearchWiringSpec(
    val templates: List<String> = emptyList(),
    val footerTemplates: List<String> = emptyList(),
    val resultsContainer: String,
    val variantBundlePrefix: String = "../",
)

/**
 * Injects the multi-language `hreflang`/`canonical` block into a header template.
 * [template] is **tree-relative** (`templates/header.thyme`), because it is
 * resolved against the bake root (reference) and `i18n/{lang}/` (variant). The
 * guard expression (e.g. a `noindex` mirror) is optional site data.
 */
public data class HreflangSpec(
    val template: String = "templates/header.thyme",
    val guardExpression: String? = null,
)

/**
 * Injects the language switcher into each `menu.thyme`. The options come from a
 * quoted-TSV catalog (`nativeName`, `flag`, `switcherLabel`); the markers are the
 * site's historical namespace.
 */
public data class LangSwitchSpec(
    val catalog: String = "language-menu-labels.tsv",
    val startMarker: String,
    val endMarker: String,
)

/**
 * Repairs the native head chrome of every variant (title, JSON-LD, description,
 * breadcrumb, hero alt). The reference-language markers and the three catalog
 * slots are site data; the repair rule is bakery's.
 */
public data class HeaderChromeSpec(
    val templates: List<String> = emptyList(),
    val markers: HeaderChromeMarkers,
    val descriptionCatalog: String = "home-chrome-labels.tsv",
    val descriptionSlot: String = "heroPitch",
    val homeCatalog: String = "interface-labels.tsv",
    val homeSlot: String = "home",
    val heroCardCatalog: String = "home-chrome-labels.tsv",
    val heroCardSlot: String = "heroCardTitle",
)
