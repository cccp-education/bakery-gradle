package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class MaquetteDesignSystemViolation(
    val kind: String,
    val detail: String,
)

public data class MaquetteDesignSystemReport(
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
public class MaquetteDesignSystemGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val maquetteSpec = spec.design.maquette
    private val designTokens = maquetteSpec.designTokens
    private val pageSelectors = maquetteSpec.pageSelectors
    private val pageMarkers = maquetteSpec.pageMarkers
    private val viewportMeta = maquetteSpec.viewportMeta
    private val headerModule = maquetteSpec.headerModule
    private val iconButtonSelector = maquetteSpec.iconButtonSelector
    private val iconButtonResetToken = maquetteSpec.iconButtonResetToken
    private val iconButtonIconSelector = maquetteSpec.iconButtonIconSelector

    public fun verify(projectDir: File): MaquetteDesignSystemReport {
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
                if (!html.contains(viewportMeta)) {
                    add(MaquetteDesignSystemViolation(MISSING_RESPONSIVE_VIEWPORT, page))
                }
                if (!html.contains(headerModule)) {
                    add(
                        MaquetteDesignSystemViolation(
                            MISSING_MOBILE_DISCLOSURE,
                            "$page → $headerModule",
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
        return pageSelectors.flatMap { (page, selectors) ->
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
        return designTokens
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
        val reset = css.indexOf(iconButtonSelector)
        if (reset < 0) return emptyList()
        val block = css.substring(reset, css.indexOf('}', reset).takeIf { it >= 0 } ?: css.length)
        val violations = mutableListOf<MaquetteDesignSystemViolation>()
        if (!block.contains(iconButtonResetToken) &&
            !block.contains(iconButtonResetToken.replace(" ", ""))
        ) {
            violations +=
                MaquetteDesignSystemViolation(
                    MISSING_ICON_BUTTON_RESET,
                    "css/style.css → $iconButtonSelector padding reset",
                )
        }
        if (!css.contains(iconButtonIconSelector)) {
            violations +=
                MaquetteDesignSystemViolation(
                    MISSING_ICON_BUTTON_RESET,
                    "css/style.css → $iconButtonIconSelector block",
                )
        }
        return violations
    }

    private fun markerViolations(maquette: File): List<MaquetteDesignSystemViolation> =
        pageMarkers.flatMap { (page, markers) ->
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

    public companion object {
        public const val MISSING_DIRECTORY: String = "<maquette-directory-missing>"
        public const val MISSING_STYLESHEET: String = "missing-stylesheet"
        public const val MISSING_DESIGN_TOKEN: String = "missing-design-token"
        public const val MISSING_PAGE_SELECTOR: String = "missing-page-selector"
        public const val MISSING_PAGE_MARKER: String = "missing-page-marker"
        public const val MISSING_ICON_BUTTON_RESET: String = "missing-icon-button-reset"
        public const val MISSING_RESPONSIVE_VIEWPORT: String = "missing-responsive-viewport"
        public const val MISSING_MOBILE_DISCLOSURE: String = "missing-mobile-disclosure"
    }
}
