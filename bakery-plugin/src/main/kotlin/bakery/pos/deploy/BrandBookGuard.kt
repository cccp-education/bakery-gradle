package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class BrandBookViolation(
    val kind: String,
    val detail: String,
)

public data class BrandBookReport(
    val violations: List<BrandBookViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the brand book contract (EPIC T-BRAND US-2', S-083).
 *
 * The cadrage S-081 (constats C-6/C-7) measured that the identity was delivered in
 * four non-contiguous sessions: sources, pipelines, palette and invariants were
 * coherent *in the product* but the reference card existed nowhere. `BRAND.adoc`
 * becomes that single EAGER reference; this guard locks it so it can never drift:
 *
 *   - the brand book exists and carries every documented anchor (`Palette`,
 *     `Variantes`, `Source de vérité`, `Régénération`, `Gardes`, `Invariants`);
 *   - `AGENT.adoc` points at it (a reference nobody reads is dead);
 *   - every palette token/value is **both** documented and the one the stylesheet
 *     actually ships — the document cannot promise a navy the CSS does not use;
 *   - the derivation tool still carries the geometry invariants (pastille 22 %,
 *     mark 90 %) and the palette values;
 *   - the vector source of truth exists, and every served derivation asset is
 *     C2PA-free (decision D4 of the cadrage);
 *   - the book names every identity guard; the guards themselves live in bakery
 *     `bakery.pos.deploy` and their existence is proven by the `posTest`
 *     compilation and execution (a missing class no longer compiles).
 *
 * This is the same anti-drift pattern as ABIDJAN `WorkspaceBom` and graphify
 * D5-RACE: the reference lives in exactly one place, and a guard ties it to the
 * artefact it describes. Byte-identity of the served copies stays owned by
 * [MaquetteParityGuard] and [JbakeDesignSystemGuard]; this guard reads the
 * documented claims, never the published bytes.
 */
public class BrandBookGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val brand = spec.brand

    public fun verify(projectDir: File): BrandBookReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return BrandBookReport(listOf(violation(MISSING_DIRECTORY, MISSING_DIRECTORY)))
        }

        val violations =
            buildList {
                addAll(brandBookViolations(projectDir))
                addAll(agentPointerViolations(projectDir))
                addAll(paletteViolations(projectDir))
                addAll(toolViolations(projectDir))
                addAll(sourceOfTruthViolations(projectDir))
                addAll(cleanlinessViolations(projectDir))
                addAll(guardViolations(projectDir))
            }
        return BrandBookReport(violations)
    }

    private fun brandBookViolations(projectDir: File): List<BrandBookViolation> {
        val book = projectDir.resolve(brand.brandBook)
        if (!book.exists()) {
            return listOf(violation(MISSING_BRAND_BOOK, brand.brandBook))
        }
        val text = book.readText()
        return brand.docAnchors
            .filterNot { text.contains(it) }
            .map { violation(MISSING_DOC_ANCHOR, "${brand.brandBook} → $it") }
    }

    /** The reference is dead if the project config never points at it. */
    private fun agentPointerViolations(projectDir: File): List<BrandBookViolation> {
        val agent = projectDir.resolve(brand.agentFile)
        if (!agent.exists()) {
            return listOf(violation(AGENT_NOT_REFERENCING, brand.agentFile))
        }
        return if (agent.readText().contains(brand.brandBook)) {
            emptyList()
        } else {
            listOf(violation(AGENT_NOT_REFERENCING, "${brand.agentFile} → ${brand.brandBook}"))
        }
    }

    /**
     * A documented token/value pair must match the stylesheet AND be spelled out in
     * the book. A document that promises a colour the CSS does not ship (or omits a
     * token it claims to freeze) is the exact drift C-7 named.
     */
    private fun paletteViolations(projectDir: File): List<BrandBookViolation> {
        val stylesheet = projectDir.resolve(brand.stylesheet)
        val book = projectDir.resolve(brand.brandBook)
        if (!stylesheet.exists() || !book.exists()) {
            return emptyList()
        }
        val css = stylesheet.readText()
        val doc = book.readText()
        return brand.palette.entries.flatMap { (token, value) ->
            val styleLine = css.lines().firstOrNull { it.contains(token) }
            buildList {
                if (styleLine == null || !styleLine.contains(value, ignoreCase = true)) {
                    add(violation(PALETTE_VALUE_DRIFT, "${brand.stylesheet} → $token (documented $value)"))
                }
                if (!doc.contains(token) || !doc.contains(value, ignoreCase = true)) {
                    add(violation(PALETTE_NOT_DOCUMENTED, "${brand.brandBook} → $token $value"))
                }
            }
        }
    }

    /** The derivation tool keeps the palette values and the geometry invariants. */
    private fun toolViolations(projectDir: File): List<BrandBookViolation> {
        val tool = projectDir.resolve(brand.derivationTool)
        if (!tool.exists()) {
            return listOf(violation(MISSING_DERIVATION_TOOL, brand.derivationTool))
        }
        val text = tool.readText()
        val book = projectDir.resolve(brand.brandBook)
        val doc = if (book.exists()) book.readText() else ""
        return buildList {
            brand.geometryInvariants
                .filterNot { text.contains(it) }
                .forEach { add(violation(MISSING_GEOMETRY_INVARIANT, "${brand.derivationTool} → $it")) }
            brand.geometryTokens
                .filterNot { doc.contains(it) }
                .forEach { add(violation(MISSING_GEOMETRY_TOKEN, "${brand.brandBook} → $it")) }
            brand.toolPaletteValues
                .filterNot { text.contains(it, ignoreCase = true) }
                .forEach { add(violation(MISSING_TOOL_PALETTE_VALUE, "${brand.derivationTool} → $it")) }
        }
    }

    private fun sourceOfTruthViolations(projectDir: File): List<BrandBookViolation> =
        if (projectDir.resolve(brand.sourceAsset).exists()) {
            emptyList()
        } else {
            listOf(violation(MISSING_SOURCE_OF_TRUTH, brand.sourceAsset))
        }

    /** Decision D4: no C2PA provenance in a served asset (a raw source may carry it). */
    private fun cleanlinessViolations(projectDir: File): List<BrandBookViolation> =
        brand.servedAssets.flatMap { path ->
            val svg = projectDir.resolve(path)
            if (svg.exists() && svg.readText().contains(C2PA_MARKER)) {
                listOf(violation(C2PA_IN_SERVED_ASSET, path))
            } else {
                emptyList()
            }
        }

    /** Every guard the book names must still exist where it is claimed to live. */
    private fun guardViolations(projectDir: File): List<BrandBookViolation> {
        val book = projectDir.resolve(brand.brandBook)
        val text = if (book.exists()) book.readText() else ""
        return brand.identityGuards.mapNotNull { guard ->
            if (text.contains(guard)) null else violation(GUARD_NOT_DOCUMENTED, "${brand.brandBook} → $guard")
        }
    }

    private fun violation(
        kind: String,
        detail: String,
    ) = BrandBookViolation(kind, detail)

    public companion object {
        public const val MISSING_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_BRAND_BOOK: String = "missing-brand-book"
        public const val MISSING_DOC_ANCHOR: String = "missing-doc-anchor"
        public const val AGENT_NOT_REFERENCING: String = "agent-not-referencing"
        public const val PALETTE_VALUE_DRIFT: String = "palette-value-drift"
        public const val PALETTE_NOT_DOCUMENTED: String = "palette-not-documented"
        public const val MISSING_DERIVATION_TOOL: String = "missing-derivation-tool"
        public const val MISSING_GEOMETRY_INVARIANT: String = "missing-geometry-invariant"
        public const val MISSING_GEOMETRY_TOKEN: String = "missing-geometry-token"
        public const val MISSING_TOOL_PALETTE_VALUE: String = "missing-tool-palette-value"
        public const val MISSING_SOURCE_OF_TRUTH: String = "missing-source-of-truth"
        public const val C2PA_IN_SERVED_ASSET: String = "c2pa-in-served-asset"
        public const val GUARD_NOT_DOCUMENTED: String = "guard-not-documented"

        private val C2PA_MARKER = "c2pa"
    }
}
