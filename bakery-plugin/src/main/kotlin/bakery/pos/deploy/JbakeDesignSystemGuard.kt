package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class JbakeDesignSystemViolation(
    val kind: String,
    val detail: String,
)

public data class JbakeDesignSystemReport(
    val violations: List<JbakeDesignSystemViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the Design System v2 the JBake site must carry.
 *
 * The redesigned prototype (`maquette/`) is the visual reference and the
 * development source of the site (S-039 for the JavaScript, EPIC T-JBAKE-DS for
 * the CSS). The promoted design system replaced the original flat layout with an
 * enriched one — palette tokens, a display font, and structural building blocks
 * (hero panel, stats band, promise grid, audience split, financing grid, support
 * layout). The site shipped by `jbake/` must carry the same system, otherwise the
 * storefront silently drifts back to the old look while `./gradlew check` stays
 * green (the same hole `MaquetteDesignSystemGuard` closes on the prototype side).
 *
 * The guard owns three contracts:
 *
 *   - the site stylesheet is the byte-identical copy of the prototype source
 *     (`maquette/css/style.css`), mirroring the S-039 JavaScript rule — one
 *     source of truth, no second stylesheet to keep in sync by hand;
 *   - the site stylesheet defines the palette tokens and the display font;
 *   - every mirrored template carries its structural markers.
 *
 * Site page *existence* is owned by [DeploymentContract]; this guard only audits
 * the templates present, so the two never overlap.
 */
public class JbakeDesignSystemGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val jbakeSpec = spec.design.jbake
    private val designTokens = jbakeSpec.designTokens
    private val compatSelectors = jbakeSpec.compatSelectors
    private val pageSelectors = jbakeSpec.pageSelectors
    private val pageMarkers = jbakeSpec.pageMarkers
    private val orphanBootstrapClasses = jbakeSpec.orphanBootstrapClasses
    private val viewportMeta = jbakeSpec.viewportMeta
    private val disclosureMounts = jbakeSpec.disclosureMounts
    private val allowedBreakpoints = jbakeSpec.allowedBreakpoints.toSet()
    private val sharedFragments = jbakeSpec.sharedFragments.toSet()
    private val nonHtmlTemplates = jbakeSpec.nonHtmlTemplates.toSet()

    public fun verify(projectDir: File): JbakeDesignSystemReport {
        val jbake = projectDir.resolve("jbake")
        if (!jbake.exists() || !jbake.isDirectory) {
            return JbakeDesignSystemReport(
                listOf(JbakeDesignSystemViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(stylesheetViolations(projectDir, jbake))
                addAll(pageSelectorViolations(jbake))
                addAll(templateViolations(jbake))
                addAll(orphanClassViolations(jbake))
                addAll(responsiveViolations(jbake))
            }
        return JbakeDesignSystemReport(violations)
    }

    /**
     * EPIC T-RESPONSIVE US-4: the site must carry the mobile contract end to end.
     *
     * The stylesheet half is owned by [ResponsiveGuard] (single source of truth
     * for the breakpoint scale). This guard owns the templating half — the parts
     * a stylesheet cannot express:
     *
     *   - the shared head fragment ships the `viewport` meta (without it a phone
     *     ignores every `@media` and the site lays out at 980px);
     *   - every page template mounts the shared header and footer (`menu.thyme` /
     *     `footer.thyme`), which is where `js/header.js` injects the hamburger
     *     disclosure — a page that drops the mount loses mobile navigation;
     *   - no page template re-introduces a page-local `@media (max-width: Npx)`
     *     outside the documented scale, the way the orphans fragmented C-2.
     */
    private fun responsiveViolations(jbake: File): List<JbakeDesignSystemViolation> {
        val violations = mutableListOf<JbakeDesignSystemViolation>()

        val head = jbake.resolve("templates/header.thyme")
        if (head.exists() && !head.readText().contains(viewportMeta)) {
            violations += JbakeDesignSystemViolation(MISSING_RESPONSIVE_VIEWPORT, "templates/header.thyme")
        }

        pageTemplates(jbake).forEach { template ->
            val body = template.readText()
            val label = "templates/${template.name}"
            disclosureMounts
                .filterNot { body.contains(it) }
                .forEach { mount ->
                    violations +=
                        JbakeDesignSystemViolation(
                            MISSING_MOBILE_DISCLOSURE_MOUNT,
                            "$label → $mount",
                        )
                }
            ORPHAN_TEMPLATE_BREAKPOINT_PATTERN
                .findAll(body)
                .map { it.groupValues[1].toInt() }
                .filterNot { it in allowedBreakpoints }
                .distinct()
                .forEach { value ->
                    violations +=
                        JbakeDesignSystemViolation(
                            ORPHAN_TEMPLATE_BREAKPOINT,
                            "$label → @media (max-width: ${value}px)",
                        )
                }
        }

        return violations
    }

    /**
     * Page templates (not the shared fragments, which carry no page mount, nor
     * the XML-mode renderers, which emit feeds/sitemaps without a `<body>`).
     */
    private fun pageTemplates(jbake: File): List<File> =
        jbake
            .resolve("templates")
            .listFiles()
            .orEmpty()
            .filter {
                it.isFile &&
                    it.name.endsWith(".thyme") &&
                    it.name !in sharedFragments &&
                    it.name !in nonHtmlTemplates
            }.sortedBy { it.name }

    /**
     * EPIC T-JBAKE-DS US-5: an editorial template must not fall back to the dead
     * Bootstrap utilities the promoted design system never replaced.
     *
     * The legacy templates (`blog`, `archive`, `post`, `tags`, `contact`) shipped
     * Bootstrap class names whose CSS was dropped with v2 (`list-group`,
     * `bg-light`, `text-muted`, `mb-4`, `page-header`, `alert`, `text-center`, …):
     * the markup still carries them but nothing styles them, so the pages render
     * flat and the defect is invisible in `check`. The guard forbids the known
     * orphans by name — a fixed list, so a *new* wrapper class is not flagged
     * (only the identified debt), and a reintroduced utility is caught.
     *
     * Thymeleaf expressions in `class="…"` are not static names and are skipped.
     */
    private fun orphanClassViolations(jbake: File): List<JbakeDesignSystemViolation> =
        pageTemplates(jbake).flatMap { template ->
            val body = template.readText()
            val label = "templates/${template.name}"
            LITERAL_CLASS_PATTERN
                .findAll(body)
                .flatMap { match -> match.groupValues[1].split(WHITESPACE) }
                .map { it.trim() }
                .filter { it in orphanBootstrapClasses }
                .distinct()
                .sorted()
                .map { JbakeDesignSystemViolation(UNDEFINED_TEMPLATE_CLASS, "$label → $it") }
                .toList()
        }

    private fun stylesheetViolations(
        projectDir: File,
        jbake: File,
    ): List<JbakeDesignSystemViolation> {
        val stylesheet = jbake.resolve("assets/css/style.css")
        if (!stylesheet.exists()) {
            return listOf(JbakeDesignSystemViolation(MISSING_STYLESHEET, "assets/css/style.css"))
        }
        val css = stylesheet.readText()
        val violations = mutableListOf<JbakeDesignSystemViolation>()

        val source = projectDir.resolve("maquette/css/style.css")
        if (source.exists() && source.readText() != css) {
            violations +=
                JbakeDesignSystemViolation(
                    DRIFTED_STYLESHEET,
                    "assets/css/style.css → maquette/css/style.css",
                )
        }

        designTokens
            .filterNot { css.contains(it) }
            .forEach { token ->
                violations += JbakeDesignSystemViolation(MISSING_DESIGN_TOKEN, "assets/css/style.css → $token")
            }

        compatSelectors
            .filterNot { css.contains(it) }
            .forEach { selector ->
                violations +=
                    JbakeDesignSystemViolation(
                        MISSING_COMPAT_SELECTOR,
                        "assets/css/style.css → $selector",
                    )
            }

        return violations
    }

    /**
     * Page-specific primitives were first drafted as page-local `<style>` blocks in
     * the prototype, then promoted into the shared design system when the page was
     * migrated (US-2 catalogue). This rule locks the promotion: once a page's
     * selectors are part of the design system, the site stylesheet must keep
     * defining them, otherwise the page silently falls back to the flat look.
     */
    private fun pageSelectorViolations(jbake: File): List<JbakeDesignSystemViolation> {
        val stylesheet = jbake.resolve("assets/css/style.css")
        if (!stylesheet.exists()) return emptyList()
        val css = stylesheet.readText()
        return pageSelectors.flatMap { (page, selectors) ->
            val source = jbake.resolve("templates/$page")
            if (!source.exists()) {
                emptyList()
            } else {
                selectors
                    .filterNot { css.contains(it) }
                    .map { selector ->
                        JbakeDesignSystemViolation(MISSING_PAGE_SELECTOR, "assets/css/style.css → $selector")
                    }
            }
        }
    }

    private fun templateViolations(jbake: File): List<JbakeDesignSystemViolation> =
        pageMarkers.flatMap { (template, markers) ->
            val source = jbake.resolve("templates/$template")
            if (!source.exists()) {
                emptyList()
            } else {
                val body = source.readText()
                markers
                    .filterNot { body.contains(it) }
                    .map { marker ->
                        JbakeDesignSystemViolation(MISSING_PAGE_MARKER, "templates/$template → $marker")
                    }
            }
        }

    public companion object {
        public const val MISSING_DIRECTORY: String = "<jbake-directory-missing>"
        public const val MISSING_STYLESHEET: String = "missing-stylesheet"
        public const val DRIFTED_STYLESHEET: String = "drifted-stylesheet"
        public const val MISSING_DESIGN_TOKEN: String = "missing-design-token"
        public const val MISSING_COMPAT_SELECTOR: String = "missing-compat-selector"
        public const val MISSING_PAGE_SELECTOR: String = "missing-page-selector"
        public const val MISSING_PAGE_MARKER: String = "missing-page-marker"
        public const val MISSING_RESPONSIVE_VIEWPORT: String = "missing-responsive-viewport"
        public const val MISSING_MOBILE_DISCLOSURE_MOUNT: String = "missing-mobile-disclosure-mount"
        public const val ORPHAN_TEMPLATE_BREAKPOINT: String = "orphan-template-breakpoint"
        public const val UNDEFINED_TEMPLATE_CLASS: String = "undefined-template-class"

        /** Literal `class="…"` values (Thymeleaf expressions filtered afterwards). */
        private val LITERAL_CLASS_PATTERN = Regex("""\bclass="([^"]*)"""")
        private val WHITESPACE = Regex("""\s+""")

        /** `@media (max-width: <N>px)` — used to detect orphan template breakpoints. */
        private val ORPHAN_TEMPLATE_BREAKPOINT_PATTERN = Regex("""@media\s*\(max-width:\s*(\d+)px""")
    }
}
