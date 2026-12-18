package bakery.talaria.deploy

import java.io.File

data class ResponsiveViolation(
    val kind: String,
    val detail: String,
)

data class ResponsiveReport(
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
class ResponsiveGuard {
    fun verify(projectDir: File): ResponsiveReport {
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

        REQUIRED_SELECTORS
            .filterNot { rules.contains(it) }
            .forEach { selector ->
                violations +=
                    ResponsiveViolation(
                        REQUIRED_SELECTOR_KINDS.getValue(selector),
                        "maquette/css/style.css → $selector",
                    )
            }

        BREAKPOINT_TOKENS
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

        MOBILE_REDUCTIONS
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
        MAX_WIDTH_BREAKPOINT
            .findAll(css)
            .map { it.groupValues[1].toInt() }
            .filterNot { it in ALLOWED_BREAKPOINTS }
            .distinct()
            .toList()

    /**
     * C-5: at a 320px viewport the usable container is [GRID_TRACK_BUDGET_PX]px, so
     * an `auto-fit` track with a larger fixed minimum overflows horizontally. The
     * safe form is `minmax(min(Npx, 100%), 1fr)`, which never matches
     * [FIXED_GRID_TRACK] because `min(` follows `minmax(`.
     */
    private fun overflowingGridTracks(css: String): List<String> =
        FIXED_GRID_TRACK
            .findAll(css)
            .filter { it.groupValues[1].toInt() > GRID_TRACK_BUDGET_PX }
            .map { it.value }
            .distinct()
            .toList()

    /** C-5: three stats split across two columns leave an orphan cell — stack them. */
    private fun hasOrphanStatsCell(css: String): Boolean = ORPHAN_STATS_CELL_RULE.containsMatchIn(css)

    /**
     * C-3 (EPIC T-RESPONSIVE, US-3): `.hero-panel` and `.audience-visual` carry
     * information a shop window must not delete (the "what you get" stats and
     * the target audiences). On small screens they are **stacked**, not hidden —
     * the decision locked in S-050. A bare `display: none` on either panel is a
     * violation; stacking them under the content keeps the information.
     */
    private fun hiddenContentPanels(css: String): List<String> =
        CONTENT_PANELS.filter { panel ->
            Regex("""$panel\s*\{[^}]*display\s*:\s*none""").containsMatchIn(css)
        }

    /**
     * The legacy `display: none` is only a violation when no disclosure
     * alternative exists: the panel may be collapsed at a breakpoint as long as
     * `.nav-toggle` and the `.main-nav.open` state can bring it back.
     */
    private fun hidesMainNavWithoutDisclosure(css: String): Boolean {
        val hidesPanel = HIDDEN_MAIN_NAV.containsMatchIn(css)
        if (!hidesPanel) return false
        val hasAlternative = css.contains(".nav-toggle") && css.contains(".main-nav.open")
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
    private fun misalignedAudiencePills(css: String): Boolean = AUDIENCE_PILL_ZIGZAG.containsMatchIn(css)

    /**
     * C-2 (US-2): `.step` contains `icon + h4 + p (+ btn)` as siblings, so a
     * `flex-direction: row` lays them all on one line — the body text of each
     * step lands beside its title with a different left edge per title width.
     * The mobile layout stacks them in a column instead.
     */
    private fun hasRowStepLayout(css: String): Boolean = ROW_STEP_RULE.containsMatchIn(css)

    /**
     * C-3 (US-2): a bare `1fr` track keeps an implicit `min-content` floor, so a
     * long unbreakable content overflows the container at 320px (measured 104px
     * of lateral scroll). `minmax(0, 1fr)` removes that floor.
     */
    private fun hasOverflowingStepsGrid(css: String): Boolean = BARE_ONE_FR_STEPS_RULE.containsMatchIn(css)

    /**
     * C-6 (EPIC T-RESPONSIVE-ALIGN US-4): S-079 brought the header flex row's
     * min-content under 320px (measured 413px → 232px) with three reductions,
     * but also added `.header-inner { overflow: hidden }` as a safety net. The
     * clip is unnecessary — the reductions are the contract — and it **cuts the
     * `.lang-menu` dropdown** (absolutely positioned below the 58px header,
     * measured y 52→392) down to a 6px sliver. The clip is a false fix.
     */
    private fun hasClippedHeaderOverflow(css: String): Boolean = CLIPPED_HEADER_RULE.containsMatchIn(css)

    /**
     * C-7 (US-4): the `.lang-menu` panel is anchored to the lang button, which
     * sits just left of the burger on the right edge. Anchoring it with
     * `left: 0` makes the 200px panel spill past the viewport (measured right
     * edge 581 > 500 at a 320px CSS viewport). The mobile rule must keep the
     * panel on-screen by anchoring it to the same right edge. The RTL rule is
     * exempt: `html[dir="rtl"] .lang-menu` legitimately opens from the left.
     */
    private fun misanchoredLangMenus(css: String): List<String> =
        LANG_MENU_LEFT_RULE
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

        REQUIRED_HEADER_MARKERS
            .filterNot { source.contains(it) }
            .forEach { marker ->
                violations +=
                    ResponsiveViolation(
                        HEADER_KINDS.getValue(marker),
                        "maquette/js/header.js → $marker",
                    )
            }

        return violations
    }

    companion object {
        /**
         * Strips CSS block comments so a banned rule quoted in documentation
         * (`/* .x { … } */`) is never mistaken for a live rule. Public so tests
         * assert on the same comment-free text the guard analyses (single tool
         * for the contract, lesson S-068).
         */
        fun stripComments(css: String): String = css.replace(Regex("""/\*[\s\S]*?\*/"""), " ")

        const val MISSING_DIRECTORY = "<maquette-directory-missing>"
        const val MISSING_STYLESHEET = "missing-stylesheet"
        const val MISSING_HEADER_MODULE = "missing-header-module"
        const val HIDDEN_NAV = "hidden-nav-without-toggle"
        const val MISSING_NAV_TOGGLE_SELECTOR = "missing-nav-toggle-selector"
        const val MISSING_OPEN_STATE = "missing-open-state"
        const val MISSING_SCREEN_READER_UTILITY = "missing-screen-reader-utility"
        const val MISSING_BREAKPOINT_SCALE = "missing-breakpoint-scale"
        const val ORPHAN_BREAKPOINT = "orphan-breakpoint"
        const val OVERFLOWING_GRID_TRACK = "overflowing-grid-track"
        const val ORPHAN_STATS_CELL = "orphan-stats-cell"
        const val HIDDEN_CONTENT_PANEL = "hidden-content-panel"
        const val MISALIGNED_AUDIENCE_PILL = "misaligned-audience-pill"
        const val ROW_STEP_LAYOUT = "row-step-layout"
        const val OVERFLOWING_STEPS_GRID = "overflowing-steps-grid"
        const val CLIPPED_HEADER_OVERFLOW = "clipped-header-overflow"
        const val MISANCHORED_LANG_MENU = "misanchored-lang-menu"
        const val MISSING_MOBILE_HEADER_REDUCTION = "missing-mobile-header-reduction"
        const val MISSING_NAV_TOGGLE = "missing-nav-toggle"
        const val MISSING_ARIA_EXPANDED = "missing-aria-expanded"
        const val MISSING_ARIA_CONTROLS = "missing-aria-controls"
        const val MISSING_PURE_CONTROLLER = "missing-pure-controller"

        /**
         * Selectors the mobile disclosure relies on. The single source of truth
         * must keep defining them, otherwise the header silently loses either the
         * hamburger or the ability to reveal the panel.
         */
        private val REQUIRED_SELECTORS = listOf(".nav-toggle", ".main-nav.open", ".sr-only")

        private val REQUIRED_SELECTOR_KINDS =
            mapOf(
                ".nav-toggle" to MISSING_NAV_TOGGLE_SELECTOR,
                ".main-nav.open" to MISSING_OPEN_STATE,
                ".sr-only" to MISSING_SCREEN_READER_UTILITY,
            )

        /** The documented 3-step breakpoint scale (EPIC T-RESPONSIVE, S-050). */
        private val BREAKPOINT_TOKENS = listOf("--bp-sm", "--bp-md", "--bp-lg")

        /** The three paliers of the scale: 600 (`sm`), 760 (`md`), 900 (`lg`). */
        private val ALLOWED_BREAKPOINTS = setOf(600, 760, 900)

        /**
         * The usable content width at a 320px viewport (`.container`: 1120px max +
         * 1.5rem padding each side) — a track minimum above it overflows (C-5).
         */
        private const val GRID_TRACK_BUDGET_PX = 272

        /** `@media (max-width: <N>px)` — used to detect orphan breakpoints (C-2). */
        private val MAX_WIDTH_BREAKPOINT = Regex("""@media\s*\(max-width:\s*(\d+)px""")

        /**
         * A fixed `minmax(Npx, 1fr)` track — the safe `minmax(min(Npx, 100%), …)`
         * form does not match because the minimum starts with `min(`, not a digit.
         */
        private val FIXED_GRID_TRACK = Regex("""minmax\(\s*(\d+)px\s*,\s*1fr\s*\)""")

        /** C-5: the two-column stats rule that leaves the third stat orphan. */
        private val ORPHAN_STATS_CELL_RULE =
            Regex("""\.stats-inner\s*\{[^}]*grid-template-columns\s*:\s*1fr\s+1fr""")

        /** C-3: information panels that must stack on small screens, never hide. */
        private val CONTENT_PANELS = listOf(".hero-panel", ".audience-visual")

        /**
         * C-1 (US-1): the desktop zig-zag is forbidden at **every** width (pilot
         * decision S-069 #1) — the audience pills must share a single left edge.
         */
        private val AUDIENCE_PILL_ZIGZAG =
            Regex("""\.audience-pill:nth-child\(even\)\s*\{[^}]*align-self\s*:\s*flex-end""")

        /** C-2 (US-2): the one-line step layout that misplaces the body text. */
        private val ROW_STEP_RULE = Regex("""\.step\s*\{[^}]*flex-direction\s*:\s*row""")

        /** C-3 (US-2): the steps grid track without a zero floor. */
        private val BARE_ONE_FR_STEPS_RULE =
            Regex("""\.steps\s*\{[^}]*grid-template-columns\s*:\s*1fr(?![^}]*minmax)""")

        /**
         * C-6 (US-4): the `.header-inner` clip S-079 added as a false fix — it
         * cuts the absolutely positioned `.lang-menu` dropdown.
         */
        private val CLIPPED_HEADER_RULE =
            Regex("""\.header-inner\s*\{[^}]*overflow\s*:\s*hidden""")

        /**
         * C-7 (US-4): a `left: 0` anchor on the lang menu panel. The selector is
         * captured so the legitimate `html[dir="rtl"]` rule can be exempt.
         */
        private val LANG_MENU_LEFT_RULE =
            Regex("""([^{}]*\.lang-menu\s*\{[^}]*left\s*:\s*0[^}]*\})""")

        /**
         * US-4: the three mobile reductions S-079 introduced to bring the header
         * flex row's min-content under 320px (measured 413px → 232px). They are
         * the contract; the removed `overflow: hidden` was not. Each pair is
         * `detail to rule` — the rule is a regex tolerant of line breaks.
         */
        private val MOBILE_REDUCTIONS =
            listOf(
                ".brand-text { display: none; }" to Regex("""\.brand-text\s*\{[^}]*display\s*:\s*none"""),
                ".cart-link span#cart-count { display: none; }" to
                    Regex("""\.cart-link\s+span#cart-count\s*\{[^}]*display\s*:\s*none"""),
                ".lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }" to
                    Regex("""\.lang-btn\s*\{[^}]*font-size\s*:\s*0\.75rem"""),
            )

        /** Markers the shared header module must keep (US-1). */
        private val REQUIRED_HEADER_MARKERS =
            listOf(
                "nav-toggle",
                "aria-expanded",
                """aria-controls="main-nav"""",
                "nav.menu",
                "createNavDisclosure",
            )

        private val HEADER_KINDS =
            mapOf(
                "nav-toggle" to MISSING_NAV_TOGGLE,
                "aria-expanded" to MISSING_ARIA_EXPANDED,
                """aria-controls="main-nav"""" to MISSING_ARIA_CONTROLS,
                "createNavDisclosure" to MISSING_PURE_CONTROLLER,
            )

        /** A `display: none` applied to the non-open `.main-nav` rule. */
        private val HIDDEN_MAIN_NAV = Regex("""\.main-nav\s*\{[^}]*display\s*:\s*none""")
    }
}
