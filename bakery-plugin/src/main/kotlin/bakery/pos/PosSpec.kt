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
data class PosSpec(
    val commerce: CommerceSpec = CommerceSpec(),
    val workflows: WorkflowSpec = WorkflowSpec(),
    val brand: BrandSpec = BrandSpec(),
    val favicon: FaviconSpec = FaviconSpec(),
    val content: ContentSpec = ContentSpec(),
    val editorial: EditorialSpec = EditorialSpec(),
    val design: DesignSpec = DesignSpec(),
)

/** Words a POS site must never claim (legal positioning). */
data class ContentSpec(
    val forbiddenPhrases: List<String> = emptyList(),
)

/** The editorial sections of the storefront pages. */
data class EditorialSpec(
    val referenceLanguages: List<String> = emptyList(),
    val sections: Map<String, List<String>> = emptyMap(),
)

/** The brand data the site ships, locked against the brand book. */
data class BrandSpec(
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
data class WorkflowSpec(
    val validate: String = "",
    val deploy: String = "",
)

/** The server-side shop catalogue data (the JS runtime mirrors the same values). */
data class CommerceSpec(
    val pricePerModule: Int = 0,
    val modulesPerFormation: Int = 0,
    val blocDiscountPct: Int = 0,
    val trainings: List<TrainingSpec> = emptyList(),
)

/** One sellable training: its identity and its canonical module prefix. */
data class TrainingSpec(
    val id: String,
    val name: String,
    val modulePrefix: String,
) {
    fun modules(modulesPerFormation: Int): List<String> = (1..modulesPerFormation).map { "$modulePrefix-m$it" }
}

/** Loads the POS data from the site model; a missing section fails fast. */
fun loadPosSpec(siteRoot: File): PosSpec {
    val modelFile = siteRoot.resolve("site.model.yml")
    require(modelFile.isFile) { "Missing site model: ${modelFile.path}" }
    val model = SiteStructureYaml.parse(modelFile.readText())
    return model.pos ?: error("site.model.yml at ${modelFile.path} has no 'pos:' section")
}

/** The served icon set and its derivation data. */
data class FaviconSpec(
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
data class DesignSpec(
    val fixedHeader: FixedHeaderSpec = FixedHeaderSpec(),
)

/** The fixed-header selectors the stylesheet and the baked DOM must satisfy. */
data class FixedHeaderSpec(
    val stickyPattern: String = "",
    val fixedPattern: String = "",
    val bodyOffsetPattern: String = "",
    val headerMount: String = "",
)
