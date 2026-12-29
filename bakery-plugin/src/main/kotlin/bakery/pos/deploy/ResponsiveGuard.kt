package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class ResponsiveViolation(
    val kind: String,
    val detail: String,
)

public data class ResponsiveReport(
    val violations: List<ResponsiveViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the mobile navigation contract of the `maquette/` prototype.
 *
 * Constat C-1 (EPIC T-RESPONSIVE, S-049): `@media (max-width: 680px) { .main-nav
 * { display: none } }` hid the main navigation with **no alternative**, so a
 * phone visitor could not reach the catalogue from the header — and the build
 * stayed green because nothing watched the responsive contract (C-6). This guard
 * makes that regression a build failure.
 *
 * The prototype owns two contracts:
 *
 *   - the stylesheet never hides `.main-nav` without the disclosure alternative
 *     (`.nav-toggle` + `.main-nav.open`) and keeps the documented 3-step
 *     breakpoint scale, the toggle selector, the open state and the screen
 *     reader utility;
 *   - the shared header ships the hamburger toggle wired `aria-expanded` /
 *     `aria-controls="main-nav"`, its localised label, and the pure
 *     `createNavDisclosure` controller the node tests exercise.
 *
 * The byte-identity of the site copy stays owned by [JbakeDesignSystemGuard];
 * this guard audits the development source only.
 *
 * US-4 (EPIC T-RESPONSIVE-ALIGN) closes the mobile header debt the previous
 * sessions reported (C-5, header overflowing at 320px, S-068) and the two
 * defects that fixing it exposed:
 *
 *   - the S-079 reductions are **locked** (`.brand-text` hidden, the cart label
 *     collapsed to its badge, the lang button compacted) so the row's
 *     min-content stays under the 288px usable at a 320px viewport (measured
 *     232px) — the C-5 fix cannot silently regress;
 *   - the `overflow: hidden` S-079 added is **forbidden**: it was unnecessary
 *     and it cut the absolutely positioned `.lang-menu` dropdown (C-6);
 *   - the `.lang-menu` mobile rule must keep its panel on-screen (anchor right,
 *     C-7) — a `left: 0` anchor spilled ~80px past a 320px viewport.
 */
public class ResponsiveGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val responsive = spec.design.responsive
    private val requiredSelectors = responsive.requiredSelectors
    private val disclosureSelectors = responsive.disclosureSelectors
    private val breakpointTokens = responsive.breakpointTokens
    private val allowedBreakpoints = responsive.allowedBreakpoints.toSet()
    private val gridTrackBudgetPx = responsive.gridTrackBudgetPx
    private val maxWidthBreakpoint = Regex(responsive.maxWidthBreakpointPattern)
    private val fixedGridTrack = Regex(responsive.fixedGridTrackPattern)
    private val orphanStatsCellRule = Regex(responsive.orphanStatsCellPattern)
    private val contentPanels = responsive.contentPanels
    private val audiencePillZigzag = Regex(responsive.audiencePillZigzagPattern)
    private val rowStepRule = Regex(responsive.rowStepPattern)
    private val bareOneFrStepsRule = Regex(responsive.bareOneFrStepsPattern)
    private val clippedHeaderRule = Regex(responsive.clippedHeaderPattern)
    private val langMenuLeftRule = Regex(responsive.langMenuLeftPattern)
    private val mobileReductions = responsive.mobileReductions.map { it.detail to Regex(it.pattern) }
    private val requiredHeaderMarkers = responsive.requiredHeaderMarkers
    private val hiddenMainNav = Regex(responsive.hiddenMainNavPattern)

    public fun verify(projectDir: File): ResponsiveReport {
        val maquette = projectDir.resolve("maquette")
        if (!maquette.exists() || !maquette.isDirectory) {
            return ResponsiveReport(
                listOf(ResponsiveViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(stylesheetViolations(maquette))
                addAll(headerViolations(maquette))
            }
        return ResponsiveReport(violations)
    }

    private fun stylesheetViolations(maquette: File): List<ResponsiveViolation> {
        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) {
            return listOf(ResponsiveViolation(MISSING_STYLESHEET, "css/style.css"))
        }
        val css = stylesheet.readText()
        // Forbidden-rule detectors run on the comment-stripped stylesheet: a rule
        // quoted inside a `/* … */` comment is documentation, never a live rule —
        // otherwise a guard whose KDoc names the banned rule would flag itself.
        // The required tokens/selectors keep scanning the raw text (the scale
        // tokens are legitimately documented in the breakpoint comment table).
        val rules = withoutComments(css)
        val violations = mutableListOf<ResponsiveViolation>()

        if (hidesMainNavWithoutDisclosure(rules)) {
            violations += ResponsiveViolation(HIDDEN_NAV, "maquette/css/style.css → .main-nav { display: none")
        }

        requiredSelectors
            .filterNot { rules.contains(it) }
            .forEach { selector ->
                violations +=
                    ResponsiveViolation(
                        REQUIRED_SELECTOR_KINDS[selector] ?: MISSING_REQUIRED_SELECTOR,
                        "maquette/css/style.css → $selector",
                    )
            }

        breakpointTokens
            .filterNot { css.contains(it) }
            .forEach { token ->
                violations += ResponsiveViolation(MISSING_BREAKPOINT_SCALE, "maquette/css/style.css → $token")
            }

        orphanBreakpoints(rules).forEach { value ->
            violations +=
                ResponsiveViolation(
                    ORPHAN_BREAKPOINT,
                    "maquette/css/style.css → @media (max-width: ${value}px)",
                )
        }

        overflowingGridTracks(rules).forEach { track ->
            violations +=
                ResponsiveViolation(
                    OVERFLOWING_GRID_TRACK,
                    "maquette/css/style.css → $track",
                )
        }

        if (hasOrphanStatsCell(rules)) {
            violations +=
                ResponsiveViolation(
                    ORPHAN_STATS_CELL,
                    "maquette/css/style.css → .stats-inner { grid-template-columns: 1fr 1fr }",
                )
        }

        hiddenContentPanels(rules).forEach { panel ->
            violations +=
                ResponsiveViolation(
                    HIDDEN_CONTENT_PANEL,
                    "maquette/css/style.css → $panel { display: none }",
                )
        }

        if (misalignedAudiencePills(rules)) {
            violations +=
                ResponsiveViolation(
                    MISALIGNED_AUDIENCE_PILL,
                    "maquette/css/style.css → .audience-pill:nth-child(even) { align-self: flex-end }",
                )
        }

        if (hasRowStepLayout(rules)) {
            violations +=
                ResponsiveViolation(
                    ROW_STEP_LAYOUT,
                    "maquette/css/style.css → .step { flex-direction: row }",
                )
        }

        if (hasOverflowingStepsGrid(rules)) {
            violations +=
                ResponsiveViolation(
                    OVERFLOWING_STEPS_GRID,
                    "maquette/css/style.css → .steps { grid-template-columns: minmax(0, 1fr) }",
                )
        }

        if (hasClippedHeaderOverflow(rules)) {
            violations +=
                ResponsiveViolation(
                    CLIPPED_HEADER_OVERFLOW,
                    "maquette/css/style.css → .header-inner { overflow: hidden }",
                )
        }

        misanchoredLangMenus(rules).forEach { rule ->
            violations +=
                ResponsiveViolation(
                    MISANCHORED_LANG_MENU,
                    "maquette/css/style.css → .lang-menu { left: 0 } → $rule",
                )
        }

        mobileReductions
            .filterNot { (_, rule) -> rule.containsMatchIn(rules) }
            .forEach { (detail, _) ->
                violations +=
                    ResponsiveViolation(
                        MISSING_MOBILE_HEADER_REDUCTION,
                        "maquette/css/style.css → $detail",
                    )
            }

        return violations
    }

    /**
     * C-2: the breakpoint scale is `--bp-sm 600` / `--bp-md 760` / `--bp-lg 900`.
     * Any other `max-width` value is an orphan that fragments the scale — the
     * four legacy ones were folded onto the three paliers in US-2 (S-051).
     */
    private fun orphanBreakpoints(css: String): List<Int> =
        maxWidthBreakpoint
            .findAll(css)
            .map { it.groupValues[1].toInt() }
            .filterNot { it in allowedBreakpoints }
            .distinct()
            .toList()

    /**
     * C-5: at a 320px viewport the usable container is [gridTrackBudgetPx]px, so
     * an `auto-fit` track with a larger fixed minimum overflows horizontally. The
     * safe form is `minmax(min(Npx, 100%), 1fr)`, which never matches
     * [fixedGridTrack] because `min(` follows `minmax(`.
     */
    private fun overflowingGridTracks(css: String): List<String> =
        fixedGridTrack
            .findAll(css)
            .filter { it.groupValues[1].toInt() > gridTrackBudgetPx }
            .map { it.value }
            .distinct()
            .toList()

    /** C-5: three stats split across two columns leave an orphan cell — stack them. */
    private fun hasOrphanStatsCell(css: String): Boolean = orphanStatsCellRule.containsMatchIn(css)

    /**
     * C-3 (EPIC T-RESPONSIVE, US-3): `.hero-panel` and `.audience-visual` carry
     * information a shop window must not delete (the "what you get" stats and
     * the target audiences). On small screens they are **stacked**, not hidden —
     * the decision locked in S-050. A bare `display: none` on either panel is a
     * violation; stacking them under the content keeps the information.
     */
    private fun hiddenContentPanels(css: String): List<String> =
        contentPanels.filter { panel ->
            Regex("""$panel\s*\{[^}]*display\s*:\s*none""").containsMatchIn(css)
        }

    /**
     * The legacy `display: none` is only a violation when no disclosure
     * alternative exists: the panel may be collapsed at a breakpoint as long as
     * `.nav-toggle` and the `.main-nav.open` state can bring it back.
     */
    private fun hidesMainNavWithoutDisclosure(css: String): Boolean {
        val hidesPanel = hiddenMainNav.containsMatchIn(css)
        if (!hidesPanel) return false
        val hasAlternative = disclosureSelectors.all { css.contains(it) }
        return !hasAlternative
    }

    /**
     * C-1 (EPIC T-RESPONSIVE-ALIGN US-1, widened EPIC T-NAV-POLISH US-1): the
     * desktop zig-zag (`.audience-pill:nth-child(even) { align-self: flex-end }`)
     * spreads the audience pills across two columns at **every** width above the
     * stacked breakpoint — measured spread 54px at 768, 182px at 1024, 230px at
     * 1280. The mobile reset added in T-RESPONSIVE-ALIGN only neutralised it
     * below `--bp-md`; the pilot wants the pills aligned **everywhere** (S-069
     * decision #1). The zig-zag rule is therefore now a violation at any width:
     * the only safe form is a single left edge (the `.audience-pill` base rule
     * already sets `align-self: flex-start`).
     */
    private fun misalignedAudiencePills(css: String): Boolean = audiencePillZigzag.containsMatchIn(css)

    /**
     * C-2 (US-2): `.step` contains `icon + h4 + p (+ btn)` as siblings, so a
     * `flex-direction: row` lays them all on one line — the body text of each
     * step lands beside its title with a different left edge per title width.
     * The mobile layout stacks them in a column instead.
     */
    private fun hasRowStepLayout(css: String): Boolean = rowStepRule.containsMatchIn(css)

    /**
     * C-3 (US-2): a bare `1fr` track keeps an implicit `min-content` floor, so a
     * long unbreakable content overflows the container at 320px (measured 104px
     * of lateral scroll). `minmax(0, 1fr)` removes that floor.
     */
    private fun hasOverflowingStepsGrid(css: String): Boolean = bareOneFrStepsRule.containsMatchIn(css)

    /**
     * C-6 (EPIC T-RESPONSIVE-ALIGN US-4): S-079 brought the header flex row's
     * min-content under 320px (measured 413px → 232px) with three reductions,
     * but also added `.header-inner { overflow: hidden }` as a safety net. The
     * clip is unnecessary — the reductions are the contract — and it **cuts the
     * `.lang-menu` dropdown** (absolutely positioned below the 58px header,
     * measured y 52→392) down to a 6px sliver. The clip is a false fix.
     */
    private fun hasClippedHeaderOverflow(css: String): Boolean = clippedHeaderRule.containsMatchIn(css)

    /**
     * C-7 (US-4): the `.lang-menu` panel is anchored to the lang button, which
     * sits just left of the burger on the right edge. Anchoring it with
     * `left: 0` makes the 200px panel spill past the viewport (measured right
     * edge 581 > 500 at a 320px CSS viewport). The mobile rule must keep the
     * panel on-screen by anchoring it to the same right edge. The RTL rule is
     * exempt: `html[dir="rtl"] .lang-menu` legitimately opens from the left.
     */
    private fun misanchoredLangMenus(css: String): List<String> =
        langMenuLeftRule
            .findAll(css)
            .mapNotNull { it.groupValues.getOrNull(1) }
            .filterNot { it.contains("rtl") }
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .distinct()
            .toList()

    /**
     * Strips CSS comments so a banned rule quoted in documentation (`/* .x {
     * … } */`) is never mistaken for a live rule. Block comments only — the
     * stylesheet uses no `//` comments.
     */
    private fun withoutComments(css: String): String = stripComments(css)

    private fun headerViolations(maquette: File): List<ResponsiveViolation> {
        val header = maquette.resolve("js/header.js")
        if (!header.exists()) {
            return listOf(ResponsiveViolation(MISSING_HEADER_MODULE, "js/header.js"))
        }
        val source = header.readText()
        val violations = mutableListOf<ResponsiveViolation>()

        requiredHeaderMarkers
            .filterNot { source.contains(it) }
            .forEach { marker ->
                violations +=
                    ResponsiveViolation(
                        HEADER_KINDS[marker] ?: MISSING_HEADER_MARKER,
                        "maquette/js/header.js → $marker",
                    )
            }

        return violations
    }

    public companion object {
        /**
         * Strips CSS block comments so a banned rule quoted in documentation
         * (`/* .x { … } */`) is never mistaken for a live rule. Public so tests
         * assert on the same comment-free text the guard analyses (single tool
         * for the contract, lesson S-068).
         */
        public fun stripComments(css: String): String = css.replace(Regex("""/\*[\s\S]*?\*/"""), " ")

        public const val MISSING_DIRECTORY: String = "<maquette-directory-missing>"
        public const val MISSING_STYLESHEET: String = "missing-stylesheet"
        public const val MISSING_HEADER_MODULE: String = "missing-header-module"
        public const val HIDDEN_NAV: String = "hidden-nav-without-toggle"
        public const val MISSING_NAV_TOGGLE_SELECTOR: String = "missing-nav-toggle-selector"
        public const val MISSING_OPEN_STATE: String = "missing-open-state"
        public const val MISSING_SCREEN_READER_UTILITY: String = "missing-screen-reader-utility"
        public const val MISSING_BREAKPOINT_SCALE: String = "missing-breakpoint-scale"
        public const val ORPHAN_BREAKPOINT: String = "orphan-breakpoint"
        public const val OVERFLOWING_GRID_TRACK: String = "overflowing-grid-track"
        public const val ORPHAN_STATS_CELL: String = "orphan-stats-cell"
        public const val HIDDEN_CONTENT_PANEL: String = "hidden-content-panel"
        public const val MISALIGNED_AUDIENCE_PILL: String = "misaligned-audience-pill"
        public const val ROW_STEP_LAYOUT: String = "row-step-layout"
        public const val OVERFLOWING_STEPS_GRID: String = "overflowing-steps-grid"
        public const val CLIPPED_HEADER_OVERFLOW: String = "clipped-header-overflow"
        public const val MISANCHORED_LANG_MENU: String = "misanchored-lang-menu"
        public const val MISSING_MOBILE_HEADER_REDUCTION: String = "missing-mobile-header-reduction"
        public const val MISSING_NAV_TOGGLE: String = "missing-nav-toggle"
        public const val MISSING_ARIA_EXPANDED: String = "missing-aria-expanded"
        public const val MISSING_ARIA_CONTROLS: String = "missing-aria-controls"
        public const val MISSING_PURE_CONTROLLER: String = "missing-pure-controller"
        public const val MISSING_REQUIRED_SELECTOR: String = "missing-required-selector"
        public const val MISSING_HEADER_MARKER: String = "missing-header-marker"

        /**
         * The contract vocabulary of the required selectors and header markers.
         * The *selectors/markers* are site data (`pos.design.responsive`); the
         * violation kinds they map to are the guard's public contract.
         */
        private val REQUIRED_SELECTOR_KINDS =
            mapOf(
                ".nav-toggle" to MISSING_NAV_TOGGLE_SELECTOR,
                ".main-nav.open" to MISSING_OPEN_STATE,
                ".sr-only" to MISSING_SCREEN_READER_UTILITY,
            )

        private val HEADER_KINDS =
            mapOf(
                "nav-toggle" to MISSING_NAV_TOGGLE,
                "aria-expanded" to MISSING_ARIA_EXPANDED,
                """aria-controls="main-nav"""" to MISSING_ARIA_CONTROLS,
                "createNavDisclosure" to MISSING_PURE_CONTROLLER,
            )
    }
}
