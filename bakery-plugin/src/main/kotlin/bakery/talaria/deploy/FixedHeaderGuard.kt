package bakery.talaria.deploy

import java.io.File

data class FixedHeaderViolation(
    val kind: String,
    val detail: String,
)

data class FixedHeaderReport(
    val violations: List<FixedHeaderViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the sticky-navigation contract of the site (EPIC T-NAV-POLISH US-2).
 *
 * Constat C-2 (S-069): on `talaria.school` the `.site-header` was declared
 * `position: sticky`, but the baked DOM is `BODY > div > header` — the fragment
 * `menu.thyme` wraps the mount point in a `<div>`, so `sticky` is **confined** to
 * that 58px parent and the header scrolls out of view (`headerTop = -600` after a
 * 600px scroll). The prototype mounts `BODY > header` directly and shows no bug,
 * so the mobile-first guard suite could not see it: a **structural false green**
 * (C-3) — the defect is invisible until the page is actually baked.
 *
 * The reference implementation (`BrandVisibilityManager`, cccp.education /
 * magic-stick) solves this with `position: fixed` (`fixed-top`) plus
 * `body { padding-top: var(--navbar-height) }`, which does not depend on the
 * fragment wrapper. This guard locks that contract on both levels:
 *
 *   - **source** (`maquette/css/style.css`, the single source of truth): the
 *     header is `fixed`, not `sticky`, and the body reserves the navbar height;
 *   - **baked output** (`verifyBaked`, the anti-false-green half): the *baked*
 *     stylesheet still pins the header **and** every baked page still carries the
 *     `#site-header` mount the injected header needs — the two facts the
 *     prototype alone cannot prove.
 *
 * The byte-identity of the site copy stays owned by [JbakeDesignSystemGuard];
 * this guard reads the source and the baked output, never the copy.
 */
class FixedHeaderGuard {
    fun verify(projectDir: File): FixedHeaderReport {
        val maquette = projectDir.resolve("maquette")
        if (!maquette.exists() || !maquette.isDirectory) {
            return FixedHeaderReport(
                listOf(FixedHeaderViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val stylesheet = maquette.resolve("css/style.css")
        if (!stylesheet.exists()) {
            return FixedHeaderReport(
                listOf(FixedHeaderViolation(MISSING_STYLESHEET, "css/style.css")),
            )
        }
        val css = stylesheet.readText()
        return FixedHeaderReport(stylesheetViolations(css, "maquette/css/style.css"))
    }

    /**
     * Anti-false-green half (C-3): the prototype can mount the header straight
     * under `<body>` where `sticky` happens to work, so a page that keeps
     * `position: sticky` in the *baked* stylesheet stays green in the source
     * guard. This level audits what the visitor actually downloads — the pinned
     * baked stylesheet and the header mount of every baked page.
     */
    fun verifyBaked(outputDir: File): FixedHeaderReport {
        if (!outputDir.exists() || !outputDir.isDirectory) {
            return FixedHeaderReport(
                listOf(FixedHeaderViolation(MISSING_DIRECTORY, MISSING_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                val stylesheet = outputDir.resolve("css/style.css")
                if (!stylesheet.exists()) {
                    add(FixedHeaderViolation(MISSING_STYLESHEET, "css/style.css"))
                } else {
                    val baked = stylesheet.readText()
                    if (!headerIsFixed(baked)) {
                        add(
                            FixedHeaderViolation(
                                BAKED_HEADER_NOT_PINNED,
                                "css/style.css → .site-header { position: fixed }",
                            ),
                        )
                    }
                }

                bakedPages(outputDir).forEach { page ->
                    if (!page.readText().contains(HEADER_MOUNT)) {
                        add(
                            FixedHeaderViolation(
                                BAKED_HEADER_MOUNT_MISSING,
                                page.name,
                            ),
                        )
                    }
                }
            }
        return FixedHeaderReport(violations)
    }

    private fun stylesheetViolations(
        css: String,
        label: String,
    ): List<FixedHeaderViolation> =
        buildList {
            if (headerIsSticky(css)) {
                add(
                    FixedHeaderViolation(
                        HEADER_STILL_STICKY,
                        "$label → .site-header { position: sticky }",
                    ),
                )
            }
            if (!headerIsFixed(css)) {
                add(
                    FixedHeaderViolation(
                        HEADER_NOT_FIXED,
                        "$label → .site-header { position: fixed }",
                    ),
                )
            }
            if (!bodyReservesNavbarHeight(css)) {
                add(
                    FixedHeaderViolation(
                        MISSING_BODY_OFFSET,
                        "$label → body { padding-top: var(--navbar-height) }",
                    ),
                )
            }
        }

    /** C-2: a `sticky` header scoped by the fragment wrapper scrolls away. */
    private fun headerIsSticky(css: String): Boolean = STICKY_HEADER_RULE.containsMatchIn(css)

    private fun headerIsFixed(css: String): Boolean = FIXED_HEADER_RULE.containsMatchIn(css)

    /** The `fixed` header leaves the flow, so the body must reserve its height. */
    private fun bodyReservesNavbarHeight(css: String): Boolean = BODY_OFFSET_RULE.containsMatchIn(css)

    private fun bakedPages(outputDir: File): List<File> =
        outputDir
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".html") }
            .sortedBy { it.name }

    companion object {
        const val MISSING_DIRECTORY = "<maquette-directory-missing>"
        const val MISSING_STYLESHEET = "missing-stylesheet"
        const val HEADER_STILL_STICKY = "header-still-sticky"
        const val HEADER_NOT_FIXED = "header-not-fixed"
        const val MISSING_BODY_OFFSET = "missing-body-offset"
        const val BAKED_HEADER_NOT_PINNED = "baked-header-not-pinned"
        const val BAKED_HEADER_MOUNT_MISSING = "baked-header-mount-missing"

        /**
         * The `sticky` rule on `.site-header` — the confined position the
         * fragment `menu.thyme` neutralises in the baked DOM (C-2).
         */
        private val STICKY_HEADER_RULE =
            Regex("""\.site-header\s*\{[^}]*position\s*:\s*sticky""")

        /** The reference position that does not depend on the fragment wrapper. */
        private val FIXED_HEADER_RULE =
            Regex("""\.site-header\s*\{[^}]*position\s*:\s*fixed""")

        /**
         * The navbar-height reservation on `body` — `fixed` takes the header out
         * of flow, so without it the first section slides under the header.
         */
        private val BODY_OFFSET_RULE =
            Regex("""body\s*\{[^}]*padding-top\s*:\s*var\(\s*--navbar-height\s*\)""")

        /**
         * The mount point `js/header.js` replaces with the injected `<header>`
         * at DOMContentLoaded.
         */
        private const val HEADER_MOUNT = """id="site-header""""
    }
}
