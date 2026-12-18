package bakery.talaria.deploy

import java.io.File

data class MaquetteDesignSystemViolation(
    val kind: String,
    val detail: String,
)

data class MaquetteDesignSystemReport(
    val violations: List<MaquetteDesignSystemViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the design system the promoted `maquette/` must carry.
 *
 * The prototype is the visual reference for the site (EPIC T-MAQUETTE-REFACTO2):
 * the redesigned pages replaced the original flat layout with an enriched design
 * system — a wider palette, a display font, and structural building blocks
 * (hero panel, stats band, promise grid, audience split, financing grid, support
 * layout). Without a guard, a later edit could silently drop one of these and
 * the prototype would drift back to the old look while `./gradlew check` stayed
 * green.
 *
 * The guard owns two contracts:
 *
 *   - the stylesheet must define the palette tokens and the display font;
 *   - every page that ships must carry its structural markers.
 *
 * Page *existence* is owned by [MaquetteParityGuard]; this guard only audits the
 * pages present, so the two guards never overlap.
 */
class MaquetteDesignSystemGuard {
    fun verify(projectDir: File): MaquetteDesignSystemReport {
        val maquette = projectDir.resolve("maquette")
        if (!maquette.exists() || !maquette.isDirectory) {
            return MaquetteDesignSystemReport(
                listOf(MaquetteDesignSystemViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(stylesheetViolations(maquette))
                addAll(pageSelectorViolations(maquette))
                addAll(markerViolations(maquette))
                addAll(responsiveViolations(maquette))
            }
        return MaquetteDesignSystemReport(violations)
    }

    /**
     * EPIC T-RESPONSIVE US-4: the prototype pages must keep the two foundations
     * of the mobile contract — the `viewport` meta (without it a phone lays the
     * page out at 980px and every breakpoint is dead) and the shared header
     * module that injects the hamburger disclosure. A page that silently drops
     * either one loses mobile navigation/scale with a green build, the exact
     * hole C-6 named.
     */
    private fun responsiveViolations(maquette: File): List<MaquetteDesignSystemViolation> =
        prototypePages(maquette).flatMap { page ->
            val html = maquette.resolve(page).readText()
            buildList {
                if (!html.contains(VIEWPORT_META)) {
                    add(MaquetteDesignSystemViolation(MISSING_RESPONSIVE_VIEWPORT, page))
                }
                if (!html.contains(HEADER_MODULE)) {
                    add(
                        MaquetteDesignSystemViolation(
                            MISSING_MOBILE_DISCLOSURE,
                            "$page → $HEADER_MODULE",
                        ),
                    )
                }
            }
        }

    private fun prototypePages(maquette: File): List<String> =
        maquette
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".html") }
            .map { it.name }
            .sorted()

    /**
     * Page-specific primitives promoted from a page-local `<style>` block into the
     * shared design system (US-2 catalogue). Once promoted, the stylesheet is the
     * single source and must keep defining them.
     */
    private fun pageSelectorViolations(maquette: File): List<MaquetteDesignSystemViolation> {
        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) return emptyList()
        val css = stylesheet.readText()
        return PAGE_SELECTORS.flatMap { (page, selectors) ->
            if (!maquette.resolve(page).exists()) {
                emptyList()
            } else {
                selectors
                    .filterNot { css.contains(it) }
                    .map { MaquetteDesignSystemViolation(MISSING_PAGE_SELECTOR, "css/style.css → $it") }
            }
        }
    }

    private fun stylesheetViolations(maquette: File): List<MaquetteDesignSystemViolation> {
        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) {
            return listOf(MaquetteDesignSystemViolation(MISSING_STYLESHEET, "css/style.css"))
        }
        val css = stylesheet.readText()
        return DESIGN_TOKENS
            .filterNot { css.contains(it) }
            .map { MaquetteDesignSystemViolation(MISSING_DESIGN_TOKEN, "css/style.css → $it") } +
            iconButtonViolations(css)
    }

    /**
     * The scroll-to-top button is a `.btn btn-primary` that only holds a 24px icon.
     * It is sized `48x48` with `box-sizing: border-box`, so the `.btn` shared padding
     * (`0.7rem 1.5rem` = 48px wide) would collapse the content box to zero and
     * shrink the SVG to width 0 — the arrow becomes invisible. The button therefore
     * owes an explicit padding reset and the icon a `display: block`.
     */
    private fun iconButtonViolations(css: String): List<MaquetteDesignSystemViolation> {
        val reset = css.indexOf("#scrollToTopBtn")
        if (reset < 0) return emptyList()
        val block = css.substring(reset, css.indexOf('}', reset).takeIf { it >= 0 } ?: css.length)
        val violations = mutableListOf<MaquetteDesignSystemViolation>()
        if (!block.contains("padding: 0") && !block.contains("padding:0")) {
            violations +=
                MaquetteDesignSystemViolation(
                    MISSING_ICON_BUTTON_RESET,
                    "css/style.css → #scrollToTopBtn padding reset",
                )
        }
        if (!css.contains("#scrollToTopBtn svg")) {
            violations +=
                MaquetteDesignSystemViolation(
                    MISSING_ICON_BUTTON_RESET,
                    "css/style.css → #scrollToTopBtn svg block",
                )
        }
        return violations
    }

    private fun markerViolations(maquette: File): List<MaquetteDesignSystemViolation> =
        PAGE_MARKERS.flatMap { (page, markers) ->
            val html = maquette.resolve(page)
            if (!html.exists()) {
                emptyList()
            } else {
                val body = html.readText()
                markers
                    .filterNot { body.contains(it) }
                    .map { MaquetteDesignSystemViolation(MISSING_PAGE_MARKER, "$page → $it") }
            }
        }

    companion object {
        const val MISSING_DIRECTORY = "<maquette-directory-missing>"
        const val MISSING_STYLESHEET = "missing-stylesheet"
        const val MISSING_DESIGN_TOKEN = "missing-design-token"
        const val MISSING_PAGE_SELECTOR = "missing-page-selector"
        const val MISSING_PAGE_MARKER = "missing-page-marker"
        const val MISSING_ICON_BUTTON_RESET = "missing-icon-button-reset"
        const val MISSING_RESPONSIVE_VIEWPORT = "missing-responsive-viewport"
        const val MISSING_MOBILE_DISCLOSURE = "missing-mobile-disclosure"

        /**
         * The responsive contract of a prototype page (US-4): the viewport meta
         * activates the breakpoint scale on phones, and `js/header.js` injects the
         * hamburger disclosure that makes the navigation reachable under 760px.
         */
        private const val VIEWPORT_META = """name="viewport""""
        private const val HEADER_MODULE = "js/header.js"

        /** Palette tokens and display font the promoted design system defines. */
        private val DESIGN_TOKENS =
            listOf(
                "--indigo",
                "--sky",
                "--sage",
                "--amber-pale",
                "--teal-light",
                "Sora",
            )

        /** Structural markers the redesigned pages must keep. */
        private val PAGE_MARKERS =
            mapOf(
                "index.html" to listOf("hero-panel", "stats-band", "promise-grid", "audience-split"),
                "catalogue.html" to listOf("catalogue-header", "catalogue-tabs", "financing-grid"),
                "support.html" to listOf("support-layout", "contact-form-card", "notes-card"),
                "panier.html" to listOf("tunnel-header", "card-body"),
                "details.html" to listOf("tunnel-header"),
                "suivi.html" to listOf("tunnel-header", "card-body"),
                "confirmation.html" to listOf("tunnel-header", "card-body"),
            )

        /**
         * Primitives the transaction tunnel relies on: the shared page header
         * (US-4) and the card body wrapper the v2 `.card` requires (v2 `.card` is
         * `padding: 0`, so content without `.card-body` collapses to the border).
         */
        private val TUNNEL_SELECTORS = listOf(".tunnel-header", ".card-body")
        private val TUNNEL_HEADER_SELECTORS = listOf(".tunnel-header")

        /**
         * Selectors promoted from a page-local `<style>` block into the shared
         * stylesheet; the single source of truth must keep defining them.
         */
        private val PAGE_SELECTORS =
            mapOf(
                "catalogue.html" to
                    listOf(
                        ".catalogue-header",
                        ".catalogue-tabs",
                        ".tab-btn",
                        ".catalogue-card",
                        ".level-badge",
                        ".financing-grid",
                        ".financing-card",
                    ),
                "support.html" to
                    listOf(
                        ".support-header",
                        ".support-layout",
                        ".contact-form-card",
                        ".contact-form-header",
                        ".contact-form-body",
                        ".support-sidebar",
                        ".notes-card",
                        ".notes-card-header",
                        ".notes-card-body",
                    ),
                "panier.html" to TUNNEL_SELECTORS,
                "details.html" to TUNNEL_HEADER_SELECTORS,
                "suivi.html" to TUNNEL_SELECTORS + ".mt-4",
                "confirmation.html" to TUNNEL_SELECTORS,
            )
    }
}
