package bakery.pos.deploy

import java.io.File

/**
 * EPIC T-LEGAL, US-3 — the shop cannot sell to consumers without its legal
 * pages.
 *
 * The guard enforces the **structure** (three pages, the mandatory sections, and
 * the footer links that make them reachable) and refuses a false certification
 * claim (`Qualiopi`). The publisher's identity and the DPO address are legal
 * facts, not code: they are written as `[À COMPLÉTER …]` placeholders and
 * reported as such — a placeholder is a tracked debt, never a silent pass, and it
 * disappears from the report the day the pilot completes the page.
 *
 * The legal texts themselves are validated by a professional before the first
 * sale (pilot gate, `CADRAGE` T-LEGAL).
 */
class LegalPagesGuard {
    fun verify(projectDir: File): LegalPagesReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return LegalPagesReport(listOf(LegalViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)))
        }

        val violations = mutableListOf<LegalViolation>()
        var placeholderFound = false
        PAGES.forEach { page ->
            val file = projectDir.resolve(page.path)
            if (!file.isFile) {
                violations += LegalViolation(MISSING_PAGE, page.path)
            } else {
                val text = file.readText()
                page.sections
                    .filterNot { text.contains(it, ignoreCase = true) }
                    .forEach { section -> violations += LegalViolation(MISSING_SECTION, "${page.path} → $section") }
                if (PLACEHOLDER_PATTERN.containsMatchIn(text)) {
                    placeholderFound = true
                    violations += LegalViolation(PLACEHOLDER, page.path)
                }
                FORBIDDEN_CLAIMS
                    .filter { text.contains(it, ignoreCase = true) }
                    .forEach { claim -> violations += LegalViolation(FALSE_CERTIFICATION, "${page.path} → $claim") }
            }
        }

        val footer = projectDir.resolve(FOOTER_MODULE)
        if (!footer.isFile) {
            violations += LegalViolation(MISSING_FOOTER, FOOTER_MODULE)
        } else {
            val text = footer.readText()
            PAGES
                .map { it.link }
                .filterNot { link -> text.contains("href=\"$link\"") }
                .forEach { link -> violations += LegalViolation(MISSING_FOOTER_LINK, "$FOOTER_MODULE → $link") }
        }

        // The publisher is not registered yet: the shop must be visibly closed and
        // the checkout must refuse to start. Symmetric rule: once the facts are
        // filled, a leftover "sales closed" notice is itself a violation.
        SALES_PAGES.forEach { path ->
            val file = projectDir.resolve(path)
            when {
                placeholderFound && !file.isFile ->
                    violations += LegalViolation(MISSING_PAGE, path)
                placeholderFound && !file.readText().contains(SALES_CLOSED_MARKER) ->
                    violations += LegalViolation(MISSING_SALES_CLOSED_NOTICE, path)
                !placeholderFound && file.isFile && file.readText().contains(SALES_CLOSED_MARKER) ->
                    violations += LegalViolation(STALE_SALES_CLOSED_NOTICE, path)
            }
        }
        val checkout = projectDir.resolve(CHECKOUT_MODULE)
        if (placeholderFound) {
            if (!checkout.isFile) {
                violations += LegalViolation(MISSING_PAGE, CHECKOUT_MODULE)
            } else if (!checkout.readText().contains(SALES_GATE_TOKEN)) {
                violations += LegalViolation(MISSING_SALES_GATE, CHECKOUT_MODULE)
            }
        }

        return LegalPagesReport(violations)
    }

    private data class Page(
        val path: String,
        val link: String,
        val sections: List<String>,
    )

    companion object {
        const val FOOTER_MODULE = "maquette/js/header.js"
        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"
        const val MISSING_PAGE = "missing-legal-page"
        const val MISSING_SECTION = "missing-legal-section"
        const val MISSING_FOOTER = "missing-footer-module"
        const val MISSING_FOOTER_LINK = "missing-legal-footer-link"
        const val PLACEHOLDER = "legal-placeholder"
        const val FALSE_CERTIFICATION = "false-certification-claim"
        const val MISSING_SALES_CLOSED_NOTICE = "missing-sales-closed-notice"
        const val STALE_SALES_CLOSED_NOTICE = "stale-sales-closed-notice"
        const val MISSING_SALES_GATE = "missing-sales-gate"

        /** The visible closure of the shop while the publisher is not registered. */
        const val SALES_CLOSED_MARKER = "sales-closed"
        private const val SALES_GATE_TOKEN = "salesClosed"
        private const val CHECKOUT_MODULE = "maquette/js/checkout.js"
        private val SALES_PAGES = listOf("maquette/panier.html", "jbake/templates/panier.thyme")

        private val PAGES =
            listOf(
                Page(
                    "jbake/content/legal.adoc",
                    "legal.html",
                    listOf("Éditeur", "Hébergeur", "Directeur de la publication"),
                ),
                Page(
                    "jbake/content/cgv.adoc",
                    "cgv.html",
                    listOf("Prix", "rétractation", "Droit applicable"),
                ),
                Page(
                    "jbake/content/confidentialite.adoc",
                    "confidentialite.html",
                    listOf("Responsable du traitement", "Données traitées", "Vos droits"),
                ),
            )

        /** A certification the shop does not hold (the site is not a certified body). */
        private val FORBIDDEN_CLAIMS = listOf("Qualiopi")

        private val PLACEHOLDER_PATTERN = Regex("""\[À COMPLÉTER""", RegexOption.IGNORE_CASE)
    }
}

data class LegalViolation(
    val kind: String,
    val detail: String,
)

data class LegalPagesReport(
    val violations: List<LegalViolation>,
) {
    /** Placeholders are a tracked legal debt, not a structural failure. */
    val structureViolations: List<LegalViolation> get() = violations.filterNot { it.kind == LegalPagesGuard.PLACEHOLDER }

    val placeholders: List<LegalViolation> get() = violations.filter { it.kind == LegalPagesGuard.PLACEHOLDER }

    val isSuccess: Boolean get() = structureViolations.isEmpty()
}
