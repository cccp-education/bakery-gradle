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
