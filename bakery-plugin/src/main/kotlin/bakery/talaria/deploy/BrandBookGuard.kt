package bakery.talaria.deploy

import java.io.File

data class BrandBookViolation(
    val kind: String,
    val detail: String,
)

data class BrandBookReport(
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
 *     `bakery.talaria.deploy` and their existence is proven by the `talariaTest`
 *     compilation and execution (a missing class no longer compiles).
 *
 * This is the same anti-drift pattern as ABIDJAN `WorkspaceBom` and graphify
 * D5-RACE: the reference lives in exactly one place, and a guard ties it to the
 * artefact it describes. Byte-identity of the served copies stays owned by
 * [MaquetteParityGuard] and [JbakeDesignSystemGuard]; this guard reads the
 * documented claims, never the published bytes.
 */
class BrandBookGuard {
    fun verify(projectDir: File): BrandBookReport {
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
        val book = projectDir.resolve(BRAND_BOOK)
        if (!book.exists()) {
            return listOf(violation(MISSING_BRAND_BOOK, BRAND_BOOK))
        }
        val text = book.readText()
        return DOC_ANCHORS
            .filterNot { text.contains(it) }
            .map { violation(MISSING_DOC_ANCHOR, "$BRAND_BOOK → $it") }
    }

    /** The reference is dead if the project config never points at it. */
    private fun agentPointerViolations(projectDir: File): List<BrandBookViolation> {
        val agent = projectDir.resolve(AGENT_FILE)
        if (!agent.exists()) {
            return listOf(violation(AGENT_NOT_REFERENCING, AGENT_FILE))
        }
        return if (agent.readText().contains(BRAND_BOOK)) {
            emptyList()
        } else {
            listOf(violation(AGENT_NOT_REFERENCING, "$AGENT_FILE → $BRAND_BOOK"))
        }
    }

    /**
     * A documented token/value pair must match the stylesheet AND be spelled out in
     * the book. A document that promises a colour the CSS does not ship (or omits a
     * token it claims to freeze) is the exact drift C-7 named.
     */
    private fun paletteViolations(projectDir: File): List<BrandBookViolation> {
        val stylesheet = projectDir.resolve(STYLESHEET)
        val book = projectDir.resolve(BRAND_BOOK)
        if (!stylesheet.exists() || !book.exists()) {
            return emptyList()
        }
        val css = stylesheet.readText()
        val doc = book.readText()
        return PALETTE.flatMap { (token, value) ->
            val styleLine = css.lines().firstOrNull { it.contains(token) }
            buildList {
                if (styleLine == null || !styleLine.contains(value, ignoreCase = true)) {
                    add(violation(PALETTE_VALUE_DRIFT, "$STYLESHEET → $token (documented $value)"))
                }
                if (!doc.contains(token) || !doc.contains(value, ignoreCase = true)) {
                    add(violation(PALETTE_NOT_DOCUMENTED, "$BRAND_BOOK → $token $value"))
                }
            }
        }
    }

    /** The derivation tool keeps the palette values and the geometry invariants. */
    private fun toolViolations(projectDir: File): List<BrandBookViolation> {
        val tool = projectDir.resolve(DERIVATION_TOOL)
        if (!tool.exists()) {
            return listOf(violation(MISSING_DERIVATION_TOOL, DERIVATION_TOOL))
        }
        val text = tool.readText()
        val book = projectDir.resolve(BRAND_BOOK)
        val doc = if (book.exists()) book.readText() else ""
        return buildList {
            GEOMETRY_INVARIANTS
                .filterNot { text.contains(it) }
                .forEach { add(violation(MISSING_GEOMETRY_INVARIANT, "$DERIVATION_TOOL → $it")) }
            GEOMETRY_TOKENS
                .filterNot { doc.contains(it) }
                .forEach { add(violation(MISSING_GEOMETRY_TOKEN, "$BRAND_BOOK → $it")) }
            TOOL_PALETTE_VALUES
                .filterNot { text.contains(it, ignoreCase = true) }
                .forEach { add(violation(MISSING_TOOL_PALETTE_VALUE, "$DERIVATION_TOOL → $it")) }
        }
    }

    private fun sourceOfTruthViolations(projectDir: File): List<BrandBookViolation> =
        if (projectDir.resolve(MARINE_SOURCE).exists()) {
            emptyList()
        } else {
            listOf(violation(MISSING_SOURCE_OF_TRUTH, MARINE_SOURCE))
        }

    /** Decision D4: no C2PA provenance in a served asset (a raw source may carry it). */
    private fun cleanlinessViolations(projectDir: File): List<BrandBookViolation> =
        SERVED_SVG_ASSETS.flatMap { path ->
            val svg = projectDir.resolve(path)
            if (svg.exists() && svg.readText().contains(C2PA_MARKER)) {
                listOf(violation(C2PA_IN_SERVED_ASSET, path))
            } else {
                emptyList()
            }
        }

    /** Every guard the book names must still exist where it is claimed to live. */
    private fun guardViolations(projectDir: File): List<BrandBookViolation> {
        val book = projectDir.resolve(BRAND_BOOK)
        val text = if (book.exists()) book.readText() else ""
        return IDENTITY_GUARDS.mapNotNull { guard ->
            if (text.contains(guard.name)) null else violation(GUARD_NOT_DOCUMENTED, "$BRAND_BOOK → ${guard.name}")
        }
    }

    private fun violation(
        kind: String,
        detail: String,
    ) = BrandBookViolation(kind, detail)

    private data class IdentityGuard(
        val name: String,
    )

    companion object {
        const val MISSING_DIRECTORY = "<project-directory-missing>"
        const val MISSING_BRAND_BOOK = "missing-brand-book"
        const val MISSING_DOC_ANCHOR = "missing-doc-anchor"
        const val AGENT_NOT_REFERENCING = "agent-not-referencing"
        const val PALETTE_VALUE_DRIFT = "palette-value-drift"
        const val PALETTE_NOT_DOCUMENTED = "palette-not-documented"
        const val MISSING_DERIVATION_TOOL = "missing-derivation-tool"
        const val MISSING_GEOMETRY_INVARIANT = "missing-geometry-invariant"
        const val MISSING_GEOMETRY_TOKEN = "missing-geometry-token"
        const val MISSING_TOOL_PALETTE_VALUE = "missing-tool-palette-value"
        const val MISSING_SOURCE_OF_TRUTH = "missing-source-of-truth"
        const val C2PA_IN_SERVED_ASSET = "c2pa-in-served-asset"
        const val GUARD_NOT_DOCUMENTED = "guard-not-documented"

        /** The EAGER reference document and the project config that points at it. */
        const val BRAND_BOOK = "BRAND.adoc"
        const val AGENT_FILE = "AGENT.adoc"

        /** The single derivation pipeline and the vector source of truth. */
        const val DERIVATION_TOOL = "tools/generate-favicon-sandal2.sh"
        const val MARINE_SOURCE = "jbake/assets/img/logo2/talaria_sandale_marine.svg"

        /** The prototype stylesheet that actually ships the palette tokens. */
        const val STYLESHEET = "maquette/css/style.css"

        /** Served SVG assets that must ship without a C2PA manifest. */
        private val SERVED_SVG_ASSETS =
            listOf(
                "maquette/img/favicon.svg",
                "jbake/assets/img/favicon.svg",
            )

        /** Sections the brand book must carry (the consolidation the cadrage asked for). */
        private val DOC_ANCHORS =
            listOf(
                "== Palette",
                "== Variantes",
                "== Source de vérité",
                "== Régénération",
                "== Gardes",
                "== Invariants",
            )

        /**
         * The palette the cadrage locked (D6), token → value as the stylesheet ships
         * it. Values are compared case-insensitively.
         */
        private val PALETTE =
            listOf(
                "--navy-dark" to "#0f1b33",
                "--navy" to "#16213e",
                "--amber" to "#d97706",
            )

        /** Palette values the derivation tool must embed (marine + cream + menu). */
        private val TOOL_PALETTE_VALUES =
            listOf(
                "#0F2E3F",
                "#fcf9f0",
            )

        /** Gabarit invariants the derivation tool carries (pastille 22 %, mark 90 %). */
        private val GEOMETRY_INVARIANTS =
            listOf(
                "22 / 100",
                "90 / 100",
            )

        /** The same invariants spelled out in the brand book. */
        private val GEOMETRY_TOKENS =
            listOf(
                "22 %",
                "90 %",
            )

        private val C2PA_MARKER = "c2pa"

        private val IDENTITY_GUARDS =
            listOf(
                IdentityGuard("FaviconGuard"),
                IdentityGuard("BrandScrollGuard"),
                IdentityGuard("MaquetteParityGuard"),
                IdentityGuard("JbakeDesignSystemGuard"),
            )
    }
}
