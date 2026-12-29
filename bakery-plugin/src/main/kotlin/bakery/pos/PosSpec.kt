package bakery.pos

import bakery.site.structure.SiteStructureYaml
import java.io.File

/**
 * T-DATA-ONLY — the **POS generation model data** of a site, declared in
 * `site.model.yml` (`pos:` section).
 *
 * The model is generic (a point-of-sale site); the values (trainings, prices,
 * brand book, workflows) are the site's data, never bakery code.
 */
public data class PosSpec(
    val schemaVersion: Int = SCHEMA_VERSION,
    val commerce: CommerceSpec = CommerceSpec(),
    val workflows: WorkflowSpec = WorkflowSpec(),
    val brand: BrandSpec = BrandSpec(),
    val favicon: FaviconSpec = FaviconSpec(),
    val content: ContentSpec = ContentSpec(),
    val editorial: EditorialSpec = EditorialSpec(),
    val design: DesignSpec = DesignSpec(),
    val firebase: FirebaseSpec = FirebaseSpec(),
    val firestore: FirestoreSpec = FirestoreSpec(),
    val phone: PhoneSpec = PhoneSpec(),
    val contact: ContactSpec = ContactSpec(),
    val maquette: MaquetteParitySpec = MaquetteParitySpec(),
) {
    public companion object {
        public const val SCHEMA_VERSION: Int = 1
    }
}

/** The Firebase bootstrap contract (footer wiring, placeholder, anti-secret). */
public data class FirebaseSpec(
    val localConfigFile: String = "",
    val configModule: String = "",
    val bootstrapModule: String = "",
    val footerTemplate: String = "",
    val footerLocalFragment: String = "",
    val footerConfigFragment: String = "",
    val footerBootstrapFragment: String = "",
    val exampleFile: String = "",
    val exampleSurface: String = "",
    val secretPatterns: List<String> = emptyList(),
)

/** The Firestore backend contract (collections, rules, indexes, anti-secret). */
public data class FirestoreSpec(
    val firebaseJson: String = "",
    val rulesFile: String = "",
    val indexesFile: String = "",
    val orders: String = "",
    val contactMessages: String = "",
    val knownCollections: List<String> = emptyList(),
    val clientModules: List<String> = emptyList(),
    val compositeFields: List<String> = emptyList(),
    val contactSearchFields: List<String> = emptyList(),
    val secretPatterns: List<String> = emptyList(),
    val rootMatch: String = "",
)

/** The international phone input contract (library version + wiring). */
public data class PhoneSpec(
    val version: String = "",
    val headerStylesheet: String = "",
    val footerLibrary: String = "",
    val footerModule: String = "",
    val footerFormatModule: String = "",
    val moduleInit: String = "",
    val formatMarker: String = "",
)

/** The shared contact-form contract (pages, Turnstile wiring, anti-secret). */
public data class ContactSpec(
    val pages: List<String> = emptyList(),
    val contactFormId: String = "",
    val turnstileMount: String = "",
    val tokenField: String = "",
    val footerTemplate: String = "",
    val turnstileWiring: List<String> = emptyList(),
    val turnstileModules: List<String> = emptyList(),
    val leakGuardedFiles: List<String> = emptyList(),
    val successMessageId: String = "",
    val successMessageName: String = "",
    val turnstileMountName: String = "",
    val tokenFieldName: String = "",
    val toastShowPattern: String = "",
    val siteKeyPattern: String = "",
)

/** The prototype/site parity inventory (modules, images, pages, plumbing). */
public data class MaquetteParitySpec(
    val mainContent: String = "",
    val skipLink: String = "",
    val contactForm: String = "",
    val phoneField: String = "",
    val skipLinkSelector: String = "",
    val firebaseWiring: List<String> = emptyList(),
    val turnstileWiring: List<String> = emptyList(),
    val secretPatterns: List<String> = emptyList(),
    val i18nAttributePattern: String = "",
    val pageLinkPattern: String = "",
    val navigationModules: List<String> = emptyList(),
    val sharedModules: List<String> = emptyList(),
    val requiredModules: List<String> = emptyList(),
    val imageExtensions: List<String> = emptyList(),
    val rawImageSources: List<String> = emptyList(),
    val rawSourceDir: String = "",
    val mirroredPages: Map<String, String> = emptyMap(),
)

/** Words a POS site must never claim (legal positioning). */
public data class ContentSpec(
    val forbiddenPhrases: List<String> = emptyList(),
)

/** The editorial sections of the storefront pages. */
public data class EditorialSpec(
    val referenceLanguages: List<String> = emptyList(),
    val sections: Map<String, List<String>> = emptyMap(),
)

/** The brand data the site ships, locked against the brand book. */
public data class BrandSpec(
    val brandBook: String = "BRAND.adoc",
    val agentFile: String = "AGENT.adoc",
    val derivationTool: String = "",
    val sourceAsset: String = "",
    val stylesheet: String = "",
    val servedAssets: List<String> = emptyList(),
    val docAnchors: List<String> = emptyList(),
    val palette: Map<String, String> = emptyMap(),
    val toolPaletteValues: List<String> = emptyList(),
    val geometryInvariants: List<String> = emptyList(),
    val geometryTokens: List<String> = emptyList(),
    val identityGuards: List<String> = emptyList(),
)

/** The CI workflows that gate a POS site (site data, never bakery code). */
public data class WorkflowSpec(
    val validate: String = "",
    val deploy: String = "",
)

/** The server-side shop catalogue data (the JS runtime mirrors the same values). */
public data class CommerceSpec(
    val pricePerModule: Int = 0,
    val modulesPerFormation: Int = 0,
    val blocDiscountPct: Int = 0,
    val trainings: List<TrainingSpec> = emptyList(),
)

/** One sellable training: its identity and its canonical module prefix. */
public data class TrainingSpec(
    val id: String,
    val name: String,
    val modulePrefix: String,
) {
    public fun modules(modulesPerFormation: Int): List<String> = (1..modulesPerFormation).map { "$modulePrefix-m$it" }
}

/**
 * Loads the POS data from the site model; a missing or incomplete section fails
 * fast (GBL-024). The guards must never run on a vacuous model: an omitted
 * section would silently disable the check that consumes it.
 */
public fun loadPosSpec(siteRoot: File): PosSpec {
    val modelFile = siteRoot.resolve("site.model.yml")
    require(modelFile.isFile) { "Missing site model: ${modelFile.path}" }
    val model = SiteStructureYaml.parse(modelFile.readText())
    val spec = model.pos ?: error("site.model.yml at ${modelFile.path} has no 'pos:' section")
    val violations = PosSpecValidator.validate(spec)
    require(violations.isEmpty()) {
        buildString {
            append("Invalid 'pos:' section in ${modelFile.path}:")
            violations.forEach { append("\n  - [${it.code}] ${it.path}: ${it.message}") }
        }
    }
    return spec
}

/** The served icon set and its derivation data. */
public data class FaviconSpec(
    val headFragments: List<String> = emptyList(),
    val bakedHeadFragments: List<String> = emptyList(),
    val sourceAssets: List<String> = emptyList(),
    val publishedAssets: List<String> = emptyList(),
    val bakedAssets: List<String> = emptyList(),
    val svgIconLink: String = "",
    val marineSource: String = "",
    val rawSourceDir: String = "",
    val bakedRawSourceDir: String = "",
    val obsoleteTool: String = "",
    val imageExtensions: Set<String> = emptySet(),
    val prototypePages: List<String> = emptyList(),
)

/** The design-system contracts of the POS storefront. */
public data class DesignSpec(
    val fixedHeader: FixedHeaderSpec = FixedHeaderSpec(),
    val brandScroll: BrandScrollSpec = BrandScrollSpec(),
    val responsive: ResponsiveSpec = ResponsiveSpec(),
    val jbake: JbakeDesignSystemSpec = JbakeDesignSystemSpec(),
    val maquette: MaquetteDesignSystemSpec = MaquetteDesignSystemSpec(),
)

/** The design system the baked JBake templates and stylesheet must carry. */
public data class JbakeDesignSystemSpec(
    val designTokens: List<String> = emptyList(),
    val compatSelectors: List<String> = emptyList(),
    val pageSelectors: Map<String, List<String>> = emptyMap(),
    val pageMarkers: Map<String, List<String>> = emptyMap(),
    val orphanBootstrapClasses: List<String> = emptyList(),
    val viewportMeta: String = "",
    val disclosureMounts: List<String> = emptyList(),
    val allowedBreakpoints: List<Int> = emptyList(),
    val sharedFragments: List<String> = emptyList(),
    val nonHtmlTemplates: List<String> = emptyList(),
)

/** The design system the prototype (`maquette/`) must carry. */
public data class MaquetteDesignSystemSpec(
    val designTokens: List<String> = emptyList(),
    val pageSelectors: Map<String, List<String>> = emptyMap(),
    val pageMarkers: Map<String, List<String>> = emptyMap(),
    val viewportMeta: String = "",
    val headerModule: String = "",
    val iconButtonSelector: String = "",
    val iconButtonResetToken: String = "",
    val iconButtonIconSelector: String = "",
)

/** The fixed-header selectors the stylesheet and the baked DOM must satisfy. */
public data class FixedHeaderSpec(
    val stickyPattern: String = "",
    val fixedPattern: String = "",
    val bodyOffsetPattern: String = "",
    val headerMount: String = "",
)

/** The brand-on-scroll contract (nav module, brand image, hero, hide rules). */
public data class BrandScrollSpec(
    val navTitleSwapper: String = "",
    val brandVisibilityManager: String = "",
    val brandTextSelector: String = "",
    val brandMarkImage: String = "",
    val brandTextPastillePattern: String = "",
    val brandMarkStyleToken: String = "",
    val brandLogoFile: String = "",
    val appleTouchLink: String = "",
    val ogImageMeta: String = "",
    val brandHeroMarker: String = "",
    val rtlBrandRule: String = "",
    val heroHomeFiles: List<String> = emptyList(),
    val hideScope: String = "",
    val scopedHiddenPattern: String = "",
    val globalHiddenPattern: String = "",
)

/** The responsive navigation contract (selectors, scale, budgets, reductions). */
public data class ResponsiveSpec(
    val requiredSelectors: List<String> = emptyList(),
    val disclosureSelectors: List<String> = emptyList(),
    val breakpointTokens: List<String> = emptyList(),
    val allowedBreakpoints: List<Int> = emptyList(),
    val gridTrackBudgetPx: Int = 0,
    val maxWidthBreakpointPattern: String = "",
    val fixedGridTrackPattern: String = "",
    val orphanStatsCellPattern: String = "",
    val contentPanels: List<String> = emptyList(),
    val audiencePillZigzagPattern: String = "",
    val rowStepPattern: String = "",
    val bareOneFrStepsPattern: String = "",
    val clippedHeaderPattern: String = "",
    val langMenuLeftPattern: String = "",
    val mobileReductions: List<PatternSpec> = emptyList(),
    val requiredHeaderMarkers: List<String> = emptyList(),
    val hiddenMainNavPattern: String = "",
)

/** A documented rule: the human detail shown on violation plus its regex. */
public data class PatternSpec(
    val detail: String = "",
    val pattern: String = "",
)
