package bakery.talaria.deploy

import java.io.File

data class FaviconViolation(
    val kind: String,
    val detail: String,
)

data class FaviconReport(
    val violations: List<FaviconViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the favicon contract of the site (EPIC T-BRAND-FAVICON2, S-078).
 *
 * The favicon is derived from the vectorised winged-sandal source
 * (`jbake/assets/img/logo2/talaria_sandale_marine.svg`, single marine path) by
 * the reproducible `tools/generate-favicon-sandal2.sh` (trimmed, square-padded,
 * C2PA-stripped). The guard locks five facts, mirroring [FixedHeaderGuard]:
 *
 *   - **source** (`maquette/` + `jbake/` dev copies): every derived asset exists
 *     (`favicon.svg` + PNG fallbacks + the root `favicon.ico`), the shipped SVG
 *     carries no C2PA provenance and keeps its marine/cream palette, the 8
 *     prototype pages link the icon set, and no deleted `draft/` folder leaks;
 *   - **baked output** (`verifyBaked`, the anti-false-green half): the baked site
 *     still ships the assets **and** the baked `<head>` of the home still links
 *     the SVG + PNG + apple-touch icons — the facts a stale template drop would
 *     silently break.
 */
class FaviconGuard {
    fun verify(projectDir: File): FaviconReport {
        val maquette = projectDir.resolve("maquette")
        val jbake = projectDir.resolve("jbake")
        if (!maquette.exists() || !maquette.isDirectory || !jbake.exists() || !jbake.isDirectory) {
            return FaviconReport(listOf(violation(MISSING_DIRECTORY, "maquette + jbake")))
        }

        val violations =
            buildList {
                addAll(assetViolations(maquette, jbake))
                addAll(headViolations(projectDir))
                addAll(cleanlinessViolations(maquette, jbake))
                addAll(rawSourceViolations(projectDir, jbake))
            }
        return FaviconReport(violations)
    }

    fun verifyBaked(outputDir: File): FaviconReport {
        if (!outputDir.exists() || !outputDir.isDirectory) {
            return FaviconReport(listOf(violation(MISSING_DIRECTORY, "baked output")))
        }

        val violations =
            buildList {
                BAKED_ASSETS.forEach { asset ->
                    if (!outputDir.resolve(asset).exists()) {
                        add(violation(BAKED_FAVICON_ASSET_MISSING, asset))
                    }
                }
                val index = outputDir.resolve("index.html")
                if (!index.exists()) {
                    add(violation(BAKED_HEAD_ICON_MISSING, "index.html"))
                } else {
                    val html = index.readText()
                    BAKED_HEAD_FRAGMENTS.forEach { fragment ->
                        if (!html.contains(fragment)) {
                            add(violation(BAKED_HEAD_ICON_MISSING, "baked index.html → $fragment"))
                        }
                    }
                }
                if (outputDir.resolve(BAKED_RAW_SOURCE_DIR).exists()) {
                    add(violation(BAKED_RAW_SOURCE_PRESENT, BAKED_RAW_SOURCE_DIR))
                }
            }
        return FaviconReport(violations)
    }

    private fun assetViolations(
        maquette: File,
        jbake: File,
    ): List<FaviconViolation> =
        buildList {
            SOURCE_ASSETS.forEach { asset ->
                if (!maquette.resolve(asset).exists()) {
                    add(violation(FAVICON_ASSET_MISSING, "maquette/$asset"))
                }
            }
            PUBLISHED_ASSETS.forEach { asset ->
                // The site serves these from `jbake/assets/` (JBake copies `assets/` to the
                // site root at bake) — the dev-copy path is `maquette/`. Resolving them at
                // the bare `jbake/<asset>` looked for `jbake/img/…`, which never exists, and
                // silently reported every published asset as missing (S-078 latent bug, CI
                // S-080).
                val baked = jbake.resolve("assets/$asset")
                if (!baked.exists()) {
                    add(violation(FAVICON_ASSET_MISSING, "jbake/assets/$asset"))
                } else {
                    val prototype = maquette.resolve(asset)
                    if (prototype.exists() && !prototype.readBytes().contentEquals(baked.readBytes())) {
                        add(violation(FAVICON_BYTE_DRIFT, asset))
                    }
                }
            }
            if (!jbake.resolve("assets/favicon.ico").exists()) {
                add(violation(FAVICON_ASSET_MISSING, "jbake/assets/favicon.ico"))
            }
        }

    private fun headViolations(projectDir: File): List<FaviconViolation> =
        buildList {
            val template = projectDir.resolve("jbake/templates/header.thyme")
            if (!template.exists()) {
                add(violation(FAVICON_HEAD_ICON_MISSING, "jbake/templates/header.thyme"))
            } else {
                val head = template.readText()
                HEAD_FRAGMENTS.forEach { fragment ->
                    if (!head.contains(fragment)) {
                        add(violation(FAVICON_HEAD_ICON_MISSING, "header.thyme → $fragment"))
                    }
                }
            }
            PROTOTYPE_PAGES.forEach { page ->
                val prototype = projectDir.resolve("maquette").resolve(page)
                if (!prototype.exists()) {
                    add(violation(FAVICON_HEAD_ICON_MISSING, "maquette/$page (missing page)"))
                } else if (!prototype.readText().contains(SVG_ICON_LINK)) {
                    add(violation(FAVICON_HEAD_ICON_MISSING, "maquette/$page → svg icon link"))
                }
            }
        }

    /** Anti-C2PA + no-legacy-draft contract on the shipped assets. */
    private fun cleanlinessViolations(
        maquette: File,
        jbake: File,
    ): List<FaviconViolation> =
        buildList {
            val svg = jbake.resolve("assets/img/favicon.svg")
            if (svg.exists() && svg.readText().contains(C2PA_MARKER)) {
                add(violation(C2PA_METADATA_BANNED, "jbake/assets/img/favicon.svg → c2pa manifest stripped"))
            }
            val generated = jbake.resolve("assets/img/favicon-32.png")
            if (!generated.exists()) {
                add(violation(FAVICON_ASSET_MISSING, "jbake/assets/img/favicon-32.png"))
            }
            val marineMarker = jbake.resolve(MARINE_SOURCE)
            if (!marineMarker.exists()) {
                add(violation(MARINE_SOURCE_MISSING, MARINE_SOURCE))
            }
        }

    private fun violation(
        kind: String,
        detail: String,
    ) = FaviconViolation(kind, detail)

    /**
     * T-BRAND US-1' (S-082) — the raw derivation workshop must not leak.
     *
     * The cadrage S-081 (C-3) measured that JBake copies `assets/` verbatim and
     * serves it, so the untouched derivation sources (`logo2/` vector originals
     * carrying a third-party C2PA manifest, the `talaria_logo*.png` exports) ended
     * up publicly downloadable. US-1' gathers them under `logo2/`, excludes the
     * whole folder from the bake with a `.jbakeignore`, and removes the obsolete
     * pipeline. These contracts lock that:
     *
     *   - [RAW_SOURCE_EXPOSED]: a raw-source folder without its `.jbakeignore` would
     *     be copied by the bake (the mechanism is folder-scoped — a bare file can
     *     never be filtered, which is why the sources live in a folder at all);
     *   - [OBSOLETE_BRAND_TOOL]: `tools/generate-brand-assets.sh` is dead code (the
     *     SVG-derived tool superseded it) — keeping it is an ambiguous reference;
     *   - [DUPLICATE_BRAND_SOURCE]: two byte-identical derivation sources are dead
     *     weight (`talaria_logo_simple_copie.png`).
     *
     * The *baked* half is [BAKED_RAW_SOURCE_PRESENT] in [verifyBaked] (an anti-
     * false-green: a stale bake that shipped the folder is caught at the output).
     */
    private fun rawSourceViolations(
        projectDir: File,
        jbake: File,
    ): List<FaviconViolation> =
        buildList {
            val rawDir = jbake.resolve(RAW_SOURCE_DIR)
            if (rawDir.exists() && !rawDir.resolve(".jbakeignore").exists()) {
                add(violation(RAW_SOURCE_EXPOSED, RAW_SOURCE_DIR))
            }
            if (projectDir.resolve(OBSOLETE_TOOL).exists()) {
                add(violation(OBSOLETE_BRAND_TOOL, OBSOLETE_TOOL))
            }
            duplicateSources(rawDir).forEach { name ->
                add(violation(DUPLICATE_BRAND_SOURCE, "$RAW_SOURCE_DIR/$name"))
            }
        }

    /** Raw sources under [dir] that share their bytes with an earlier file (by name order). */
    private fun duplicateSources(dir: File): List<String> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val seen = mutableMapOf<Pair<Int, Int>, String>()
        val duplicates = mutableListOf<String>()
        dir
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .sortedBy { it.name }
            .forEach { file ->
                val bytes = file.readBytes()
                // Array equality by content needs the wrapper; size is a cheap first cut.
                val key = bytes.size to bytes.contentHashCode()
                val previous = seen.putIfAbsent(key, file.name)
                if (previous != null && bytes.contentEquals(dir.resolve(previous).readBytes())) {
                    duplicates += file.name
                }
            }
        return duplicates
    }

    companion object {
        const val MISSING_DIRECTORY = "<maquette-or-jbake-directory-missing>"
        const val FAVICON_ASSET_MISSING = "favicon-asset-missing"
        const val FAVICON_BYTE_DRIFT = "favicon-byte-drift"
        const val FAVICON_HEAD_ICON_MISSING = "favicon-head-icon-missing"
        const val C2PA_METADATA_BANNED = "c2pa-metadata-banned"
        const val MARINE_SOURCE_MISSING = "marine-source-missing"
        const val BAKED_FAVICON_ASSET_MISSING = "baked-favicon-asset-missing"
        const val BAKED_HEAD_ICON_MISSING = "baked-head-icon-missing"
        const val RAW_SOURCE_EXPOSED = "raw-source-exposed"
        const val OBSOLETE_BRAND_TOOL = "obsolete-brand-tool"
        const val DUPLICATE_BRAND_SOURCE = "duplicate-brand-source"
        const val BAKED_RAW_SOURCE_PRESENT = "baked-raw-source-present"

        /** Head wiring the shared template must carry (EPIC T-BRAND-FAVICON2). */
        private val HEAD_FRAGMENTS =
            listOf(
                """<link rel="icon" type="image/svg+xml"""",
                "img/favicon.svg",
                "img/favicon-32.png",
                "apple-touch-icon",
            )

        /** Baked head fragments (same contract, rootpath-resolved). */
        private val BAKED_HEAD_FRAGMENTS = listOf("favicon.svg", "img/favicon-32.png", "apple-touch-icon")

        /** Assets derived by tools/generate-favicon-sandal2.sh, in the dev source. */
        private val SOURCE_ASSETS =
            listOf(
                "img/favicon.svg",
                "img/favicon-32.png",
                "img/favicon.png",
                "img/apple-touch-icon.png",
                "img/og-image.png",
                "img/favicon.ico",
            )

        /** The same assets, at the paths the site serves (ico at the assets root). */
        private val PUBLISHED_ASSETS =
            listOf(
                "img/favicon.svg",
                "img/favicon-32.png",
                "img/favicon.png",
                "img/apple-touch-icon.png",
                "img/og-image.png",
            )

        /**
         * What the baked site must download. The ICO is published at the **assets
         * root** (`jbake/assets/favicon.ico` → `favicon.ico`), never under `img/`
         * (the S-078 piège); only the derived PNG/SVG variants live in `img/`.
         */
        private val BAKED_ASSETS =
            listOf(
                "favicon.svg",
                "favicon-32.png",
                "favicon.png",
                "apple-touch-icon.png",
                "og-image.png",
            ).map { "img/$it" } + listOf("favicon.ico", "css/style.css")

        /** The prototype head must carry the same svg icon link (relative path). */
        const val SVG_ICON_LINK = """<link rel="icon" type="image/svg+xml" href="img/favicon.svg">"""

        /** The vector source the assets are derived from (untracked? — tracked). */
        const val MARINE_SOURCE = "assets/img/logo2/talaria_sandale_marine.svg"

        /**
         * T-BRAND US-1' — the derivation workshop folder, excluded from the bake by
         * its own `.jbakeignore` (JBake's `directoryOnlyIfNotIgnored` is folder-scoped;
         * a bare file can never be filtered). All raw sources live here.
         */
        const val RAW_SOURCE_DIR = "assets/img/logo2"

        /** The published path the baked tree must never carry (anti-false-green). */
        const val BAKED_RAW_SOURCE_DIR = "img/logo2"

        /** The obsolete brand derivation pipeline superseded by the SVG-derived tool. */
        const val OBSOLETE_TOOL = "tools/generate-brand-assets.sh"

        /** Image formats the raw-source duplicate check considers. */
        private val IMAGE_EXTENSIONS = setOf("png", "svg")

        /** The C2PA manifest marker banned from shipped assets. */
        const val C2PA_MARKER = "c2pa"

        /** The 7 prototype pages whose head carries the icon set. */
        private val PROTOTYPE_PAGES =
            listOf(
                "catalogue.html",
                "confirmation.html",
                "details.html",
                "index.html",
                "panier.html",
                "suivi.html",
                "support.html",
            )
    }
}
