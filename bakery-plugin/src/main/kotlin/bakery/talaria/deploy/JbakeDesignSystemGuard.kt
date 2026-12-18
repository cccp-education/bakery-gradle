package bakery.talaria.deploy

import java.io.File

data class JbakeDesignSystemViolation(
    val kind: String,
    val detail: String,
)

data class JbakeDesignSystemReport(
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
class JbakeDesignSystemGuard {
    fun verify(projectDir: File): JbakeDesignSystemReport {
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
        if (head.exists() && !head.readText().contains(VIEWPORT_META)) {
            violations += JbakeDesignSystemViolation(MISSING_RESPONSIVE_VIEWPORT, "templates/header.thyme")
        }

        pageTemplates(jbake).forEach { template ->
            val body = template.readText()
            val label = "templates/${template.name}"
            DISCLOSURE_MOUNTS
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
                .filterNot { it in ALLOWED_BREAKPOINTS }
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
                    it.name !in SHARED_FRAGMENTS &&
                    it.name !in NON_HTML_TEMPLATES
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
                .filter { it in ORPHAN_BOOTSTRAP_CLASSES }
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

        DESIGN_TOKENS
            .filterNot { css.contains(it) }
            .forEach { token ->
                violations += JbakeDesignSystemViolation(MISSING_DESIGN_TOKEN, "assets/css/style.css → $token")
            }

        COMPAT_SELECTORS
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
        return PAGE_SELECTORS.flatMap { (page, selectors) ->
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
        PAGE_MARKERS.flatMap { (template, markers) ->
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

    companion object {
        const val MISSING_DIRECTORY = "<jbake-directory-missing>"
        const val MISSING_STYLESHEET = "missing-stylesheet"
        const val DRIFTED_STYLESHEET = "drifted-stylesheet"
        const val MISSING_DESIGN_TOKEN = "missing-design-token"
        const val MISSING_COMPAT_SELECTOR = "missing-compat-selector"
        const val MISSING_PAGE_SELECTOR = "missing-page-selector"
        const val MISSING_PAGE_MARKER = "missing-page-marker"
        const val MISSING_RESPONSIVE_VIEWPORT = "missing-responsive-viewport"
        const val MISSING_MOBILE_DISCLOSURE_MOUNT = "missing-mobile-disclosure-mount"
        const val ORPHAN_TEMPLATE_BREAKPOINT = "orphan-template-breakpoint"
        const val UNDEFINED_TEMPLATE_CLASS = "undefined-template-class"

        /**
         * The mobile contract of the templating layer (US-4): the viewport meta
         * lives in the shared head fragment, and `js/header.js` injects the
         * hamburger disclosure through the nav/footer mount points every page
         * template declares.
         */
        private const val VIEWPORT_META = """name="viewport""""
        private val DISCLOSURE_MOUNTS = listOf("menu.thyme::menu", "footer.thyme::footer")

        /** Literal `class="…"` values (Thymeleaf expressions filtered afterwards). */
        private val LITERAL_CLASS_PATTERN = Regex("""\bclass="([^"]*)"""")
        private val WHITESPACE = Regex("""\s+""")

        /**
         * Bootstrap utilities dropped by the promoted design system: the editorial
         * templates must express their layout with the shared primitives instead
         * (US-5). The v2 replacements are `post-list`, `post-header`, `toast`,
         * `muted`, `card`/`card-body`, `badge`, `section-title`, `chip`.
         */
        private val ORPHAN_BOOTSTRAP_CLASSES =
            setOf(
                "alert",
                "alert-danger",
                "alert-success",
                "bg-light",
                "border-0",
                "border-bottom",
                "list-group",
                "list-group-flush",
                "list-group-item",
                "me-2",
                "mb-4",
                "pb-2",
                "page-header",
                "ps-0",
                "text-center",
                "text-dark",
                "text-decoration-none",
                "text-muted",
            )

        /** The documented 3-step breakpoint scale (`ResponsiveGuard` owns it). */
        private val ALLOWED_BREAKPOINTS = setOf(600, 760, 900)
        private val ORPHAN_TEMPLATE_BREAKPOINT_PATTERN = Regex("""@media\s*\(max-width:\s*(\d+)px""")

        /** Shared fragments and XML-mode templates carry no page-level mount. */
        private val SHARED_FRAGMENTS = setOf("header.thyme", "menu.thyme", "footer.thyme")
        private val NON_HTML_TEMPLATES = setOf("feed.thyme", "sitemap.thyme")

        /** Palette tokens and display font the adopted design system defines. */
        private val DESIGN_TOKENS =
            listOf(
                "--indigo",
                "--sky",
                "--sage",
                "--amber-pale",
                "--teal-light",
                "Sora",
            )

        /**
         * Selectors the shared JavaScript modules need on the brand: `nav.js`
         * `BrandVisibilityManager` (EPIC T-NAV-POLISH US-3) fades `.brand-text`
         * in on scroll, so the site keeps the rule. (`NavTitleSwapper` and its
         * `.brand.scrolled` compatibility selector were removed with the port.)
         */
        private val COMPAT_SELECTORS =
            listOf(
                ".brand-text",
            )

        /**
         * Structural markers each migrated template source must keep, per US.
         * Extended page by page as the migration progresses (US-1 index, US-2
         * catalogue, US-3 support, US-4 transaction tunnel).
         */
        private val PAGE_MARKERS =
            mapOf(
                "index.thyme" to listOf("hero-panel", "stats-band", "promise-grid", "audience-split"),
                "catalogue.thyme" to listOf("catalogue-header", "catalogue-tabs", "financing-grid"),
                "support.thyme" to listOf("support-layout", "contact-form-card", "notes-card"),
                "panier.thyme" to listOf("tunnel-header", "card-body"),
                "details.thyme" to listOf("tunnel-header"),
                "suivi.thyme" to listOf("tunnel-header", "card-body"),
                "confirmation.thyme" to listOf("tunnel-header", "card-body"),
                // EPIC T-JBAKE-DS US-5 — editorial pages migrated to the shared primitives.
                "about.thyme" to listOf("section-title"),
                "contact.thyme" to listOf("contact-form-card", "toast"),
                "blog.thyme" to listOf("post-header", "card-body"),
                "post.thyme" to listOf("post-header", "post-meta"),
                "archive.thyme" to listOf("post-list", "post-date"),
                "tags.thyme" to listOf("post-list", "post-date"),
            )

        /**
         * Primitives the transaction tunnel relies on: the shared page header
         * (US-4) and the card body wrapper the v2 `.card` requires (v2 `.card` is
         * `padding: 0`, so content without `.card-body` collapses to the border).
         */
        private val TUNNEL_SELECTORS = listOf(".tunnel-header", ".card-body")
        private val TUNNEL_HEADER_SELECTORS = listOf(".tunnel-header")

        /**
         * Page-local selectors promoted into the shared design system, per page.
         * The site stylesheet must keep defining them once the page relies on them.
         */
        private val PAGE_SELECTORS =
            mapOf(
                "catalogue.thyme" to
                    listOf(
                        ".catalogue-header",
                        ".catalogue-tabs",
                        ".tab-btn",
                        ".catalogue-card",
                        ".level-badge",
                        ".financing-grid",
                        ".financing-card",
                    ),
                "support.thyme" to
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
                "panier.thyme" to TUNNEL_SELECTORS,
                "details.thyme" to TUNNEL_HEADER_SELECTORS,
                "suivi.thyme" to TUNNEL_SELECTORS + ".mt-4",
                "confirmation.thyme" to TUNNEL_SELECTORS,
            )
    }
}
