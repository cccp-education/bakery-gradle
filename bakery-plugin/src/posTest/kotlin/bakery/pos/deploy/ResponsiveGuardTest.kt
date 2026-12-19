package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class ResponsiveGuardTest {
    @Test
    fun `verify passes when the maquette carries the mobile navigation disclosure`() {
        val result = ResponsiveGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Responsive violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports the legacy hidden navigation reintroduced without a toggle`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(
                CSS
                    .replace(".main-nav.open { display: flex; }", "")
                    .replace(NAV_TOGGLE_MARKER, LEGACY_HIDE),
            )

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.HIDDEN_NAV,
                "maquette/css/style.css → .main-nav { display: none",
            ),
        )
    }

    @Test
    fun `verify reports a header without the hamburger toggle`() {
        val project = baseProject()
        File(project, "maquette/js/header.js").writeText(HEADER.replace("nav-toggle", "nav-broken"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_NAV_TOGGLE,
                "maquette/js/header.js → nav-toggle",
            ),
        )
    }

    @Test
    fun `verify reports a toggle without aria-expanded`() {
        val project = baseProject()
        File(project, "maquette/js/header.js")
            .writeText(HEADER.replace("aria-expanded=\"false\" aria-controls=\"main-nav\"", ""))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_ARIA_EXPANDED,
                "maquette/js/header.js → aria-expanded",
            ),
        )
    }

    @Test
    fun `verify reports a toggle whose aria-controls does not target the nav panel`() {
        val project = baseProject()
        File(project, "maquette/js/header.js")
            .writeText(HEADER.replace("aria-controls=\"main-nav\"", "aria-controls=\"other\""))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_ARIA_CONTROLS,
                "maquette/js/header.js → aria-controls=\"main-nav\"",
            ),
        )
    }

    @Test
    fun `verify reports the missing pure disclosure controller`() {
        val project = baseProject()
        File(project, "maquette/js/header.js")
            .writeText(HEADER.replace("function createNavDisclosure", "function legacyToggle"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_PURE_CONTROLLER,
                "maquette/js/header.js → createNavDisclosure",
            ),
        )
    }

    @Test
    fun `verify reports a stylesheet that dropped the nav toggle selector`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".nav-toggle {", ".nav-wrong {"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_NAV_TOGGLE_SELECTOR,
                "maquette/css/style.css → .nav-toggle",
            ),
        )
    }

    @Test
    fun `verify reports a stylesheet that dropped the open panel state`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".main-nav.open { display: flex; }", ""))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_OPEN_STATE,
                "maquette/css/style.css → .main-nav.open",
            ),
        )
    }

    @Test
    fun `verify reports a stylesheet that dropped the screen reader utility`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".sr-only {", ".sr-broken {"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_SCREEN_READER_UTILITY,
                "maquette/css/style.css → .sr-only",
            ),
        )
    }

    @Test
    fun `verify reports an orphan breakpoint outside the documented scale`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(SCALE_MARKER, "@media (max-width: 720px) { .promise-grid { grid-template-columns: 1fr; } }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.ORPHAN_BREAKPOINT,
                "maquette/css/style.css → @media (max-width: 720px)",
            ),
        )
    }

    @Test
    fun `verify reports a fixed grid track that overflows a 320px viewport`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(GRIDS_MARKER, ".grid-2 { grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.OVERFLOWING_GRID_TRACK,
                "maquette/css/style.css → minmax(300px, 1fr)",
            ),
        )
    }

    @Test
    fun `verify reports the orphan stats cell at the small breakpoint`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(STATS_MARKER, "@media (max-width: 600px) { .stats-inner { grid-template-columns: 1fr 1fr; } }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.ORPHAN_STATS_CELL,
                "maquette/css/style.css → .stats-inner { grid-template-columns: 1fr 1fr }",
            ),
        )
    }

    @Test
    fun `verify reports the hero panel hidden instead of stacked on small screens`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(HERO_MARKER, "@media (max-width: 900px) { .hero-panel { display: none; } }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.HIDDEN_CONTENT_PANEL,
                "maquette/css/style.css → .hero-panel { display: none }",
            ),
        )
    }

    @Test
    fun `verify reports the audience visual hidden instead of stacked on small screens`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(AUDIENCE_MARKER, "@media (max-width: 760px) { .audience-visual { display: none; } }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.HIDDEN_CONTENT_PANEL,
                "maquette/css/style.css → .audience-visual { display: none }",
            ),
        )
    }

    @Test
    fun `verify reports audience pills left misaligned at every width`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(AUDIENCE_MARKER, ".audience-pill:nth-child(even) { align-self: flex-end; }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISALIGNED_AUDIENCE_PILL,
                "maquette/css/style.css → .audience-pill:nth-child(even) { align-self: flex-end }",
            ),
        )
    }

    @Test
    fun `verify reports a step laid out in a row on small screens`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(STEPS_MARKER, ".step { flex-direction: row; }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.ROW_STEP_LAYOUT,
                "maquette/css/style.css → .step { flex-direction: row }",
            ),
        )
    }

    @Test
    fun `verify reports a steps grid track without a zero floor`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(STEPS_MARKER, ".steps { grid-template-columns: 1fr; }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.OVERFLOWING_STEPS_GRID,
                "maquette/css/style.css → .steps { grid-template-columns: minmax(0, 1fr) }",
            ),
        )
    }

    @Test
    fun `verify reports an undocumented breakpoint scale`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("--bp-md", "--bp-orphan"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_BREAKPOINT_SCALE,
                "maquette/css/style.css → --bp-md",
            ),
        )
    }

    @Test
    fun `verify reports the header clip that cuts the language dropdown`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(
                CSS.replace(
                    ".lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }",
                    ".lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }\n  .header-inner { overflow: hidden; }",
                ),
            )

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.CLIPPED_HEADER_OVERFLOW,
                "maquette/css/style.css → .header-inner { overflow: hidden }",
            ),
        )
    }

    @Test
    fun `verify reports a language menu anchored off the right edge`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".lang-menu { right: 0; left: auto; }", ".lang-menu { right: auto; left: 0; }"))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISANCHORED_LANG_MENU,
                "maquette/css/style.css → .lang-menu { left: 0 } → .lang-menu { right: auto; left: 0; }",
            ),
        )
    }

    @Test
    fun `verify leaves the legitimate RTL left anchor alone`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(
                CSS.replace(
                    ".lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }",
                    ".lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }\nhtml[dir=\"rtl\"] .lang-menu { right: auto; left: 0; }",
                ),
            )

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("The RTL lang-menu left anchor must stay legitimate: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a header that dropped a mobile overflow reduction`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".brand-text { display: none; }", ""))

        val result = ResponsiveGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(
                ResponsiveGuard.MISSING_MOBILE_HEADER_REDUCTION,
                "maquette/css/style.css → .brand-text { display: none; }",
            ),
        )
    }

    @Test
    fun `verify reports the missing maquette directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-responsive-${System.nanoTime()}")

        val result = ResponsiveGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ResponsiveViolation(ResponsiveGuard.MISSING_DIRECTORY, ResponsiveGuard.MISSING_DIRECTORY),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria maquette`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = ResponsiveGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Responsive violations: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-responsive-test-${System.nanoTime()}")

        File(dir, "maquette/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "maquette/js/header.js").also { it.parentFile.mkdirs() }.writeText(HEADER)

        return dir
    }

    private companion object {
        private const val NAV_TOGGLE_MARKER = "/* nav-toggle */"
        private const val LEGACY_HIDE = ".main-nav { display: none; }"
        private const val SCALE_MARKER = "/* scale */"
        private const val GRIDS_MARKER = "/* grids */"
        private const val STATS_MARKER = "/* stats */"
        private const val HERO_MARKER = "/* hero */"
        private const val AUDIENCE_MARKER = "/* audience */"
        private const val STEPS_MARKER = "/* steps */"

        private val HEADER =
            """
            <button type="button" class="nav-toggle" id="nav-toggle" aria-expanded="false" aria-controls="main-nav">
              <span class="sr-only" data-i18n="nav.menu">Menu</span>
            </button>
            <nav class="main-nav" id="main-nav"></nav>
            function createNavDisclosure(options) { return null; }
            """.trimIndent()

        private val CSS =
            """
            /* BREAKPOINT SCALE: --bp-sm 600 / --bp-md 760 / --bp-lg 900 */
            .nav-toggle { display: none; }
            .main-nav.open { display: flex; }
            .sr-only { position: absolute; }
            /* nav-toggle */
            /* scale */
            /* grids */
            .grid-2 { grid-template-columns: repeat(auto-fit, minmax(min(300px, 100%), 1fr)); }
            .grid-3 { grid-template-columns: repeat(auto-fit, minmax(min(240px, 100%), 1fr)); }
            /* stats */
            @media (max-width: 600px) { .stats-inner { grid-template-columns: 1fr; } }
            /* hero */
            /* audience */
            /* steps */
            @media (max-width: 760px) {
              .steps { grid-template-columns: minmax(0, 1fr); }
              .step { flex-direction: column; }
              .brand-text { display: none; }
              .cart-link span#cart-count { display: none; }
              .lang-btn { font-size: 0.75rem; padding: 0.38rem 0.55rem; }
              .lang-menu { right: 0; left: auto; }
            }
            """.trimIndent()
    }
}
