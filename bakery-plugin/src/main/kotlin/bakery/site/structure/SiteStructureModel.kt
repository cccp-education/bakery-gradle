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
public data class SiteStructureModel(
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
    /**
     * SS-7-6 — the deployment policy (generic guards) and the artifact baseline
     * are site data. Absent means `verifyDeployedSite` is a strict no-op.
     */
    val deployment: DeploymentSpec? = null,
    /**
     * T-DATA-ONLY — the POS generation-model data (`mode: pos`). Absent means the
     * site does not run the POS acceptance (`posTest`).
     */
    val pos: bakery.pos.PosSpec? = null,
) {
    public companion object {
        public const val SCHEMA_VERSION: Int = 1
    }
}

/**
 * SS-7-6 — the deployment gate data: the generic [bakery.i18n.deploy.DeploymentPolicy]
 * fields and the site-owned artifact-integrity baseline.
 *
 * The values are data (never site logic): the bakery task composes
 * `VariantDeploymentAudit` + `ArtifactIntegrityScanner` and fails on any new
 * defect. `artifactBaseline` is a path relative to the site root.
 */
public data class DeploymentSpec(
    val excludePrefixes: List<String> = listOf("draft", ".well-known"),
    val neutralAttributes: Set<String> = emptySet(),
    val neutralSegments: Set<String> = emptySet(),
    val machineTemplates: Set<String> = emptySet(),
    val blogIndexPath: String = "blog.adoc",
    val pageTypeAttribute: String = ":jbake-type:",
    val footerTemplatePath: String = "templates/footer.thyme",
    val footerMarker: String = "",
    val artifactBaseline: String = "",
    /** Optional baseline of known blank diagram paths (one per line). */
    val diagramBaseline: String = "",
    /**
     * SS-7-7 — the documented article-coverage backlog (`lang|path,…` per line).
     * Absent or blank means a complete corpus: any missing article fails.
     */
    val languageCoverageBaseline: String = "",
    /** Roots of the pre-unification sidecar trees that must not reappear. */
    val legacyTrees: List<String> = emptyList(),
    /** Interface labels that are foreign residue in the reference language. */
    val referenceLabelResidue: Set<String> = emptySet(),
    /** Header template carrying the localised SEO head (`canonical`, `og:*`). */
    val headerTemplate: String = "header.thyme",
    /** Menu template carrying the language switcher (`data-lang`). */
    val menuTemplate: String = "menu.thyme",
) {
    public fun toPolicy(
        languages: List<String>,
        referenceLanguage: String,
    ): bakery.i18n.deploy.DeploymentPolicy =
        bakery.i18n.deploy.DeploymentPolicy(
            supportedLanguages = languages,
            referenceLanguage = referenceLanguage,
            excludePrefixes = excludePrefixes,
            neutralAttributes = neutralAttributes,
            neutralSegments = neutralSegments,
            machineTemplates = machineTemplates,
            blogIndexPath = blogIndexPath,
            pageTypeAttribute = pageTypeAttribute,
            footerTemplatePath = footerTemplatePath,
            footerMarker = footerMarker,
        )
}

/**
 * A sub-site is an **instance overlay** of a mode (D10), not a new mode:
 * magic-stick is mounted under `/magic-stick/` on the `software-lib` host.
 */
public data class SubSiteSpec(
    val id: String,
    val mount: String,
    val parent: SiteStructureMode = SiteStructureMode.SOFTWARE_LIB,
)

/**
 * Identity fields are placeholders in the versioned model; their concrete
 * values live in the gitignored `site.yml`.
 */
public data class IdentitySpec(
    val name: String,
    val host: String,
    val defaultLocale: String,
)

/**
 * The multilingual strategy of the instance, reusing bakery's [I18nMode]
 * vocabulary (`auto` resolves from the layout).
 */
public data class I18nSpec(
    val mode: I18nMode = I18nMode.AUTO,
    val source: String = "fr",
    val languages: List<String> = emptyList(),
    val dictionaries: List<String> = emptyList(),
)

/**
 * Project-relative directories of the JBake project (JBake supports custom
 * `asset.folder`, `content.folder`, `template.folder`).
 */
public data class StructureDirectories(
    val bakeRoot: String = "jbake",
    val content: String = "content",
    val templates: String = "templates",
    val assets: String = "assets",
    val i18n: String = "i18n",
    val maquette: String = "maquette",
    /** Optional native "Table of contents" labels (one property per language). */
    val tocTitleLabels: String = "",
)

/**
 * One rendered section of the site. [content] is null for generated indexes
 * (e.g. the blog listing), otherwise it is the source path under `content`.
 */
public data class SectionSpec(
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
public data class TemplateSpec(
    val required: List<String>,
    val fragments: List<String> = emptyList(),
)

/**
 * Chrome slots and the i18n keys each slot must resolve.
 */
public data class ChromeSpec(
    val slots: Map<String, ChromeSlot> = emptyMap(),
)

public data class ChromeSlot(
    val keys: List<String> = emptyList(),
)

/**
 * Guards the host enables for this instance. The mode decides which guards are
 * applicable; `verifySiteStructure` refuses inconsistent combinations.
 */
public data class GuardSpec(
    val artifactIntegrity: Boolean = false,
    val languageCoverage: Boolean = false,
    val referenceLanguage: Boolean = false,
    val draftExclusion: Boolean = false,
    val langSwitchReachability: Boolean = false,
)
