package bakery.talaria.deploy

import java.io.File

data class BrandScrollViolation(
    val kind: String,
    val detail: String,
)

data class BrandScrollReport(
    val violations: List<BrandScrollViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the brand-on-scroll contract of the site (EPIC T-NAV-POLISH US-3).
 *
 * Constat C-4/C-5 (S-069): talaria shipped a bespoke `NavTitleSwapper` in
 * `maquette/js/nav.js` that swapped the brand at a blunt 40px threshold and
 * produced the bugged « Ttalaria.school ». The reference (`BrandVisibilityManager`,
 * cccp.education / magic-stick, verified live) instead shows the **icon alone** at
 * the top and fades the **name** in proportionally as the hero scrolls past, the
 * name living in a dedicated brand element of the hero at the top.
 *
 * This guard locks that contract on both levels, mirroring [FixedHeaderGuard]:
 *
 *   - **source** (the single source of truth): the nav module carries
 *     `BrandVisibilityManager` and targets `.brand-text`, never the removed
 *     `NavTitleSwapper`; the stylesheet hides `.brand-text` at the top and keeps
 *     the RTL rule that mirrors the icon/name order; the home carries a dedicated
 *     `.brand-hero` (prototype **and** template);
 *   - **baked output** (`verifyBaked`, the anti-false-green half): the *baked*
 *     stylesheet still hides the brand text, the baked `js/nav.js` still carries
 *     the manager, and the baked home still carries the brand hero — the facts the
 *     build must not let drift silently.
 *
 * The byte-identity of the site copies stays owned by [MaquetteParityGuard] (JS)
 * and [JbakeDesignSystemGuard] (CSS); this guard reads the source and the baked
 * output, never the copies.
 */
class BrandScrollGuard {
    fun verify(projectDir: File): BrandScrollReport {
        val maquette = projectDir.resolve("maquette")
        if (!maquette.exists() || !maquette.isDirectory) {
            return BrandScrollReport(
                listOf(BrandScrollViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(navModuleViolations(maquette))
                addAll(stylesheetViolations(projectDir, maquette))
                addAll(brandHeroViolations(projectDir, maquette))
                addAll(brandLogoViolations(maquette))
            }
        return BrandScrollReport(violations)
    }

    /**
     * Anti-false-green half (mirrors constat C-3): the prototype can carry the
     * contract while the *baked* site silently drops it (a template edit, a stale
     * copy). This level audits what the visitor actually downloads — the hidden
     * brand text, the management module and the brand hero.
     */
    fun verifyBaked(outputDir: File): BrandScrollReport {
        if (!outputDir.exists() || !outputDir.isDirectory) {
            return BrandScrollReport(
                listOf(BrandScrollViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                val stylesheet = outputDir.resolve("css/style.css")
                if (!stylesheet.exists()) {
                    add(BrandScrollViolation(MISSING_STYLESHEET, "css/style.css"))
                } else {
                    val css = stylesheet.readText()
                    if (GLOBAL_HIDDEN_BRAND_TEXT_RULE.containsMatchIn(css)) {
                        add(
                            BrandScrollViolation(
                                GLOBAL_HIDDEN_BRAND_TEXT,
                                "css/style.css → .brand-text { opacity: 0 } (must be scoped to $HIDE_SCOPE)",
                            ),
                        )
                    }
                    if (!scopedBrandTextHidden(css)) {
                        add(
                            BrandScrollViolation(
                                BAKED_BRAND_TEXT_NOT_HIDDEN,
                                "css/style.css → $HIDE_SCOPE .brand-text { opacity: 0 }",
                            ),
                        )
                    }
                }

                val nav = outputDir.resolve("js/nav.js")
                if (!nav.exists()) {
                    add(BrandScrollViolation(MISSING_NAV_MODULE, "js/nav.js"))
                } else if (!nav.readText().contains(BRAND_VISIBILITY_MANAGER)) {
                    add(
                        BrandScrollViolation(
                            BAKED_BRAND_VISIBILITY_MISSING,
                            "js/nav.js → $BRAND_VISIBILITY_MANAGER",
                        ),
                    )
                }

                val index = outputDir.resolve("index.html")
                if (!index.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_HERO, "index.html"))
                } else if (!index.readText().contains(BRAND_HERO_MARKER)) {
                    add(BrandScrollViolation(BAKED_BRAND_HERO_MISSING, "index.html"))
                }

                val logo = outputDir.resolve(BRAND_LOGO_FILE)
                if (!logo.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_LOGO, BRAND_LOGO_FILE))
                }

                val head = outputDir.resolve("index.html").let { if (it.exists()) it.readText() else "" }
                if (!head.contains(APPLE_TOUCH_LINK) || !head.contains(OG_IMAGE_META)) {
                    add(
                        BrandScrollViolation(
                            BAKED_BRAND_HEAD_MISSING,
                            "index.html → apple-touch-icon + og:image",
                        ),
                    )
                }
            }
        return BrandScrollReport(violations)
    }

    private fun navModuleViolations(maquette: File): List<BrandScrollViolation> {
        val nav = maquette.resolve("js/nav.js")
        if (!nav.exists()) {
            return listOf(BrandScrollViolation(MISSING_NAV_MODULE, "js/nav.js"))
        }
        val source = nav.readText()
        return buildList {
            if (source.contains(NAV_TITLE_SWAPPER)) {
                add(
                    BrandScrollViolation(
                        BRAND_SWAPPER_STILL_PRESENT,
                        "js/nav.js → $NAV_TITLE_SWAPPER",
                    ),
                )
            }
            if (!source.contains(BRAND_VISIBILITY_MANAGER)) {
                add(
                    BrandScrollViolation(
                        MISSING_BRAND_VISIBILITY,
                        "js/nav.js → $BRAND_VISIBILITY_MANAGER",
                    ),
                )
            }
            if (!source.contains(BRAND_TEXT_SELECTOR)) {
                add(
                    BrandScrollViolation(
                        MISSING_BRAND_TEXT_SELECTOR,
                        "js/nav.js → $BRAND_TEXT_SELECTOR",
                    ),
                )
            }
        }
    }

    private fun stylesheetViolations(
        projectDir: File,
        maquette: File,
    ): List<BrandScrollViolation> {
        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) {
            return listOf(BrandScrollViolation(MISSING_STYLESHEET, "css/style.css"))
        }
        val css = stylesheet.readText()
        return buildList {
            addAll(hiddenBrandTextViolations(css, "maquette/css/style.css"))
            if (!css.contains(RTL_BRAND_RULE)) {
                add(
                    BrandScrollViolation(
                        MISSING_RTL_BRAND,
                        "maquette/css/style.css → $RTL_BRAND_RULE",
                    ),
                )
            }
        }
    }

    /**
     * The name is hidden in the nav **only where the brand hero hands it back** —
     * i.e. the home. A bare `.brand-text { opacity: 0 }` leaks to every other page
     * (catalogue, panier, suivi…), where no brand hero exists and the manager never
     * runs, so the site name would stay invisible forever. The hide rule must be
     * **scoped** to `body:has(.brand-hero)`; a global hide rule is a violation.
     */
    private fun hiddenBrandTextViolations(
        css: String,
        label: String,
    ): List<BrandScrollViolation> =
        buildList {
            if (GLOBAL_HIDDEN_BRAND_TEXT_RULE.containsMatchIn(css)) {
                add(
                    BrandScrollViolation(
                        GLOBAL_HIDDEN_BRAND_TEXT,
                        "$label → .brand-text { opacity: 0 } (must be scoped to $HIDE_SCOPE)",
                    ),
                )
            }
            if (!scopedBrandTextHidden(css)) {
                add(
                    BrandScrollViolation(
                        MISSING_HIDDEN_BRAND_TEXT,
                        "$label → $HIDE_SCOPE .brand-text { opacity: 0 }",
                    ),
                )
            }
        }

    /** The brand hero belongs to the home: the prototype and its template. */
    private fun brandHeroViolations(
        projectDir: File,
        maquette: File,
    ): List<BrandScrollViolation> =
        HERO_HOME_FILES.mapNotNull { path ->
            val file =
                if (path.startsWith("maquette/")) {
                    maquette.resolve(path.removePrefix("maquette/"))
                } else {
                    projectDir.resolve(path)
                }
            when {
                !file.exists() -> BrandScrollViolation(MISSING_BRAND_HERO, path)
                !file.readText().contains(BRAND_HERO_MARKER) ->
                    BrandScrollViolation(MISSING_BRAND_HERO, path)
                else -> null
            }
        }

    /**
     * The nav brand must show the real logo. `header.js` (source of dev, shared by
     * the prototype and the site) carries the `<img class="brand-mark">` pointing at
     * `logo.png` with a path resolved relative to the script (`../img/logo.png`, so
     * it survives the nested `blog/2025/…` pages) — never the old `TS` text pastille.
     * The stylesheet styles the image, and the asset exists in the dev source.
     */
    private fun brandLogoViolations(maquette: File): List<BrandScrollViolation> {
        val violations =
            buildList {
                val header = maquette.resolve("js/header.js")
                if (!header.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_LOGO_REF, "js/header.js"))
                } else {
                    val js = header.readText()
                    if (!js.contains(BRAND_MARK_IMG)) {
                        add(
                            BrandScrollViolation(
                                MISSING_BRAND_LOGO_REF,
                                "js/header.js → $BRAND_MARK_IMG",
                            ),
                        )
                    }
                    if (TS_TEXT_PASTILLE.containsMatchIn(js)) {
                        add(
                            BrandScrollViolation(
                                BRAND_TS_PASTILLE_STILL_PRESENT,
                                "js/header.js → span.brand-mark>TS< (must be the logo image)",
                            ),
                        )
                    }
                }
                val css = maquette.resolve("css/style.css")
                if (!css.exists()) {
                    add(BrandScrollViolation(MISSING_STYLESHEET, "css/style.css"))
                } else if (!css.readText().contains(BRAND_MARK_IMG_CSS)) {
                    add(
                        BrandScrollViolation(
                            MISSING_BRAND_LOGO_STYLE,
                            "maquette/css/style.css → $BRAND_MARK_IMG_CSS",
                        ),
                    )
                }
                val logo = maquette.resolve(BRAND_LOGO_FILE)
                if (!logo.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_LOGO, BRAND_LOGO_FILE))
                }
            }
        return violations
    }

    /** The name is hidden at the top, scoped to the home that carries the hero. */
    private fun scopedBrandTextHidden(css: String): Boolean = SCOPED_HIDDEN_BRAND_TEXT_RULE.containsMatchIn(css)

    companion object {
        const val MISSING_DIRECTORY = "<maquette-directory-missing>"
        const val MISSING_STYLESHEET = "missing-stylesheet"
        const val MISSING_NAV_MODULE = "missing-nav-module"
        const val BRAND_SWAPPER_STILL_PRESENT = "brand-swapper-still-present"
        const val MISSING_BRAND_VISIBILITY = "missing-brand-visibility"
        const val MISSING_BRAND_TEXT_SELECTOR = "missing-brand-text-selector"
        const val MISSING_HIDDEN_BRAND_TEXT = "missing-hidden-brand-text"
        const val GLOBAL_HIDDEN_BRAND_TEXT = "global-hidden-brand-text"
        const val MISSING_RTL_BRAND = "missing-rtl-brand"
        const val MISSING_BRAND_HERO = "missing-brand-hero"
        const val BAKED_BRAND_TEXT_NOT_HIDDEN = "baked-brand-text-not-hidden"
        const val BAKED_BRAND_VISIBILITY_MISSING = "baked-brand-visibility-missing"
        const val BAKED_BRAND_HERO_MISSING = "baked-brand-hero-missing"
        const val MISSING_BRAND_LOGO_REF = "missing-brand-logo-ref"
        const val BRAND_TS_PASTILLE_STILL_PRESENT = "brand-ts-pastille-still-present"
        const val MISSING_BRAND_LOGO_STYLE = "missing-brand-logo-style"
        const val MISSING_BRAND_LOGO = "missing-brand-logo"
        const val BAKED_BRAND_HEAD_MISSING = "baked-brand-head-missing"

        /** The nav brand image the shared `header.js` must render. */
        private const val BRAND_MARK_IMG =
            "<img class=\"brand-mark\" src=\"\${SCRIPT_BASE}../img/logo.png\""

        /** The old text pastille replaced by the logo image. */
        private val TS_TEXT_PASTILLE = Regex("""brand-mark[^>]*>\s*TS\s*<""")

        /** The stylesheet must actually style the brand image (not the old grid). */
        private const val BRAND_MARK_IMG_CSS = "object-fit: contain"

        /** The brand logo asset in the dev source (`maquette/img/logo.png`). */
        private const val BRAND_LOGO_FILE = "img/logo.png"

        private const val APPLE_TOUCH_LINK = "apple-touch-icon"
        private const val OG_IMAGE_META = "og:image"

        /** The bugged bespoke swap (C-4) the reference port replaces. */
        private const val NAV_TITLE_SWAPPER = "NavTitleSwapper"

        /** The reference implementation ported from cccp.education / magic-stick. */
        private const val BRAND_VISIBILITY_MANAGER = "BrandVisibilityManager"

        /** The nav name element the manager fades in (`opacity: progress`). */
        private const val BRAND_TEXT_SELECTOR = ".brand-text"

        /** The dedicated home element carrying the site name at the top. */
        private const val BRAND_HERO_MARKER = "brand-hero"

        /** The RTL rule putting the name to the left of the icon in the nav. */
        private const val RTL_BRAND_RULE = """html[dir="rtl"] .brand"""

        /** The home files that must carry the brand hero (prototype + template). */
        private val HERO_HOME_FILES =
            listOf(
                "maquette/index.html",
                "jbake/templates/index.thyme",
            )

        /** The scope that hides the name only on the home carrying the brand hero. */
        private const val HIDE_SCOPE = "body:has(.brand-hero)"

        /**
         * `.brand-text` hidden at the top, **scoped** to the page that carries the
         * brand hero (`body:has(.brand-hero)`) — the manager raises its opacity as
         * the hero scrolls past (reference behaviour). Every other page keeps the
         * name visible next to the icon.
         */
        private val SCOPED_HIDDEN_BRAND_TEXT_RULE =
            Regex("""body:has\(\.brand-hero\)\s+\.brand-text\s*\{[^}]*opacity\s*:\s*0""")

        /**
         * A **global** `.brand-text { opacity: 0 }` — the pilot bug: the name stays
         * invisible on every page that has no brand hero (catalogue, panier, suivi…).
         */
        private val GLOBAL_HIDDEN_BRAND_TEXT_RULE =
            Regex("""(?:^|[},])\s*\.brand-text\s*\{[^}]*opacity\s*:\s*0""")
    }
}
