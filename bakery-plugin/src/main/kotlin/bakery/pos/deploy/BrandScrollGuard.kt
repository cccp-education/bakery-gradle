package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class BrandScrollViolation(
    val kind: String,
    val detail: String,
)

public data class BrandScrollReport(
    val violations: List<BrandScrollViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the brand-on-scroll contract of the site (EPIC T-NAV-POLISH US-3).
 *
 * Constat C-4/C-5 (S-069): the site shipped a bespoke `NavTitleSwapper` in
 * `maquette/js/nav.js` that swapped the brand at a blunt 40px threshold and
 * produced a duplicated initial in the displayed name. The reference (`BrandVisibilityManager`,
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
public class BrandScrollGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val brandScroll = spec.design.brandScroll
    private val navTitleSwapper = brandScroll.navTitleSwapper
    private val brandVisibilityManager = brandScroll.brandVisibilityManager
    private val brandTextSelector = brandScroll.brandTextSelector
    private val brandMarkImg = brandScroll.brandMarkImage
    private val tsTextPastille = Regex(brandScroll.brandTextPastillePattern)
    private val brandMarkImgCss = brandScroll.brandMarkStyleToken
    private val brandLogoFile = brandScroll.brandLogoFile
    private val appleTouchLink = brandScroll.appleTouchLink
    private val ogImageMeta = brandScroll.ogImageMeta
    private val brandHeroMarker = brandScroll.brandHeroMarker
    private val rtlBrandRule = brandScroll.rtlBrandRule
    private val heroHomeFiles = brandScroll.heroHomeFiles
    private val hideScope = brandScroll.hideScope
    private val scopedHiddenBrandTextRule = Regex(brandScroll.scopedHiddenPattern)
    private val globalHiddenBrandTextRule = Regex(brandScroll.globalHiddenPattern)

    public fun verify(projectDir: File): BrandScrollReport {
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
    public fun verifyBaked(outputDir: File): BrandScrollReport {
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
                    if (globalHiddenBrandTextRule.containsMatchIn(css)) {
                        add(
                            BrandScrollViolation(
                                GLOBAL_HIDDEN_BRAND_TEXT,
                                "css/style.css → .brand-text { opacity: 0 } (must be scoped to $hideScope)",
                            ),
                        )
                    }
                    if (!scopedBrandTextHidden(css)) {
                        add(
                            BrandScrollViolation(
                                BAKED_BRAND_TEXT_NOT_HIDDEN,
                                "css/style.css → $hideScope .brand-text { opacity: 0 }",
                            ),
                        )
                    }
                }

                val nav = outputDir.resolve("js/nav.js")
                if (!nav.exists()) {
                    add(BrandScrollViolation(MISSING_NAV_MODULE, "js/nav.js"))
                } else if (!nav.readText().contains(brandVisibilityManager)) {
                    add(
                        BrandScrollViolation(
                            BAKED_BRAND_VISIBILITY_MISSING,
                            "js/nav.js → $brandVisibilityManager",
                        ),
                    )
                }

                val index = outputDir.resolve("index.html")
                if (!index.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_HERO, "index.html"))
                } else if (!index.readText().contains(brandHeroMarker)) {
                    add(BrandScrollViolation(BAKED_BRAND_HERO_MISSING, "index.html"))
                }

                val logo = outputDir.resolve(brandLogoFile)
                if (!logo.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_LOGO, brandLogoFile))
                }

                val head = outputDir.resolve("index.html").let { if (it.exists()) it.readText() else "" }
                if (!head.contains(appleTouchLink) || !head.contains(ogImageMeta)) {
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
            if (source.contains(navTitleSwapper)) {
                add(
                    BrandScrollViolation(
                        BRAND_SWAPPER_STILL_PRESENT,
                        "js/nav.js → $navTitleSwapper",
                    ),
                )
            }
            if (!source.contains(brandVisibilityManager)) {
                add(
                    BrandScrollViolation(
                        MISSING_BRAND_VISIBILITY,
                        "js/nav.js → $brandVisibilityManager",
                    ),
                )
            }
            if (!source.contains(brandTextSelector)) {
                add(
                    BrandScrollViolation(
                        MISSING_BRAND_TEXT_SELECTOR,
                        "js/nav.js → $brandTextSelector",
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
            if (!css.contains(rtlBrandRule)) {
                add(
                    BrandScrollViolation(
                        MISSING_RTL_BRAND,
                        "maquette/css/style.css → $rtlBrandRule",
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
            if (globalHiddenBrandTextRule.containsMatchIn(css)) {
                add(
                    BrandScrollViolation(
                        GLOBAL_HIDDEN_BRAND_TEXT,
                        "$label → .brand-text { opacity: 0 } (must be scoped to $hideScope)",
                    ),
                )
            }
            if (!scopedBrandTextHidden(css)) {
                add(
                    BrandScrollViolation(
                        MISSING_HIDDEN_BRAND_TEXT,
                        "$label → $hideScope .brand-text { opacity: 0 }",
                    ),
                )
            }
        }

    /** The brand hero belongs to the home: the prototype and its template. */
    private fun brandHeroViolations(
        projectDir: File,
        maquette: File,
    ): List<BrandScrollViolation> =
        heroHomeFiles.mapNotNull { path ->
            val file =
                if (path.startsWith("maquette/")) {
                    maquette.resolve(path.removePrefix("maquette/"))
                } else {
                    projectDir.resolve(path)
                }
            when {
                !file.exists() -> BrandScrollViolation(MISSING_BRAND_HERO, path)
                !file.readText().contains(brandHeroMarker) ->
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
                    if (!js.contains(brandMarkImg)) {
                        add(
                            BrandScrollViolation(
                                MISSING_BRAND_LOGO_REF,
                                "js/header.js → $brandMarkImg",
                            ),
                        )
                    }
                    if (tsTextPastille.containsMatchIn(js)) {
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
                } else if (!css.readText().contains(brandMarkImgCss)) {
                    add(
                        BrandScrollViolation(
                            MISSING_BRAND_LOGO_STYLE,
                            "maquette/css/style.css → $brandMarkImgCss",
                        ),
                    )
                }
                val logo = maquette.resolve(brandLogoFile)
                if (!logo.exists()) {
                    add(BrandScrollViolation(MISSING_BRAND_LOGO, brandLogoFile))
                }
            }
        return violations
    }

    /** The name is hidden at the top, scoped to the home that carries the hero. */
    private fun scopedBrandTextHidden(css: String): Boolean = scopedHiddenBrandTextRule.containsMatchIn(css)

    public companion object {
        public const val MISSING_DIRECTORY: String = "<maquette-directory-missing>"
        public const val MISSING_STYLESHEET: String = "missing-stylesheet"
        public const val MISSING_NAV_MODULE: String = "missing-nav-module"
        public const val BRAND_SWAPPER_STILL_PRESENT: String = "brand-swapper-still-present"
        public const val MISSING_BRAND_VISIBILITY: String = "missing-brand-visibility"
        public const val MISSING_BRAND_TEXT_SELECTOR: String = "missing-brand-text-selector"
        public const val MISSING_HIDDEN_BRAND_TEXT: String = "missing-hidden-brand-text"
        public const val GLOBAL_HIDDEN_BRAND_TEXT: String = "global-hidden-brand-text"
        public const val MISSING_RTL_BRAND: String = "missing-rtl-brand"
        public const val MISSING_BRAND_HERO: String = "missing-brand-hero"
        public const val BAKED_BRAND_TEXT_NOT_HIDDEN: String = "baked-brand-text-not-hidden"
        public const val BAKED_BRAND_VISIBILITY_MISSING: String = "baked-brand-visibility-missing"
        public const val BAKED_BRAND_HERO_MISSING: String = "baked-brand-hero-missing"
        public const val MISSING_BRAND_LOGO_REF: String = "missing-brand-logo-ref"
        public const val BRAND_TS_PASTILLE_STILL_PRESENT: String = "brand-ts-pastille-still-present"
        public const val MISSING_BRAND_LOGO_STYLE: String = "missing-brand-logo-style"
        public const val MISSING_BRAND_LOGO: String = "missing-brand-logo"
        public const val BAKED_BRAND_HEAD_MISSING: String = "baked-brand-head-missing"
    }
}
