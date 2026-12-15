package bakery.site.structure

import bakery.i18n.model.I18nMode
import bakery.site.appearance.AppearanceSpec
import com.fasterxml.jackson.annotation.JsonInclude

/**
 * BKY-SITE-STRUCTURES SS-1 — the data-free description of a site instance.
 *
 * This model is **versioned with the site** (`site.model.yml`) and contains no
 * prose and no secret: identity values are `{{…}}` placeholders resolved from
 * the gitignored `site.yml` at execution time. Structural fields (sections,
 * templates, slots, guards) are the contract the bakery tasks consume.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class SiteStructureModel(
    val schemaVersion: Int = SCHEMA_VERSION,
    val mode: SiteStructureMode,
    val subsite: SubSiteSpec? = null,
    val identity: IdentitySpec,
    val i18n: I18nSpec = I18nSpec(),
    val structure: StructureDirectories = StructureDirectories(),
    val sections: List<SectionSpec> = emptyList(),
    val templates: TemplateSpec,
    val chrome: ChromeSpec = ChromeSpec(),
    val guards: GuardSpec = GuardSpec(),
    /**
     * CHE-SITE-DATA-ONLY SS-7-4 — the declared appearance passes (chrome ×6,
     * hreflang, search, langswitch, contact legend, pagefind scope, header
     * chrome). Absent means no appearance pass runs, so existing models are
     * unchanged.
     */
    val appearance: AppearanceSpec? = null,
) {
    companion object {
        const val SCHEMA_VERSION: Int = 1
    }
}

/**
 * A sub-site is an **instance overlay** of a mode (D10), not a new mode:
 * magic-stick is mounted under `/magic-stick/` on the `software-lib` host.
 */
data class SubSiteSpec(
    val id: String,
    val mount: String,
    val parent: SiteStructureMode = SiteStructureMode.SOFTWARE_LIB,
)

/**
 * Identity fields are placeholders in the versioned model; their concrete
 * values live in the gitignored `site.yml`.
 */
data class IdentitySpec(
    val name: String,
    val host: String,
    val defaultLocale: String,
)

/**
 * The multilingual strategy of the instance, reusing bakery's [I18nMode]
 * vocabulary (`auto` resolves from the layout).
 */
data class I18nSpec(
    val mode: I18nMode = I18nMode.AUTO,
    val source: String = "fr",
    val languages: List<String> = emptyList(),
    val dictionaries: List<String> = emptyList(),
)

/**
 * Project-relative directories of the JBake project (JBake supports custom
 * `asset.folder`, `content.folder`, `template.folder`).
 */
data class StructureDirectories(
    val bakeRoot: String = "jbake",
    val content: String = "content",
    val templates: String = "templates",
    val assets: String = "assets",
    val i18n: String = "i18n",
    val maquette: String = "maquette",
)

/**
 * One rendered section of the site. [content] is null for generated indexes
 * (e.g. the blog listing), otherwise it is the source path under `content`.
 */
data class SectionSpec(
    val id: String,
    val path: String,
    val type: String,
    val template: String,
    val content: String? = null,
)

/**
 * Templates and fragments the mode requires. Names are files without the
 * template engine extension (`.thyme`), which is checked against the tree by
 * `verifySiteStructure`.
 */
data class TemplateSpec(
    val required: List<String>,
    val fragments: List<String> = emptyList(),
)

/**
 * Chrome slots and the i18n keys each slot must resolve.
 */
data class ChromeSpec(
    val slots: Map<String, ChromeSlot> = emptyMap(),
)

data class ChromeSlot(
    val keys: List<String> = emptyList(),
)

/**
 * Guards the host enables for this instance. The mode decides which guards are
 * applicable; `verifySiteStructure` refuses inconsistent combinations.
 */
data class GuardSpec(
    val artifactIntegrity: Boolean = false,
    val languageCoverage: Boolean = false,
    val referenceLanguage: Boolean = false,
    val draftExclusion: Boolean = false,
    val langSwitchReachability: Boolean = false,
)
