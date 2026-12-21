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

        return LegalPagesReport(violations)
    }

    private data class Page(val path: String, val link: String, val sections: List<String>)

    companion object {
        const val FOOTER_MODULE = "maquette/js/header.js"
        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"
        const val MISSING_PAGE = "missing-legal-page"
        const val MISSING_SECTION = "missing-legal-section"
        const val MISSING_FOOTER = "missing-footer-module"
        const val MISSING_FOOTER_LINK = "missing-legal-footer-link"
        const val PLACEHOLDER = "legal-placeholder"
        const val FALSE_CERTIFICATION = "false-certification-claim"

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

data class LegalViolation(val kind: String, val detail: String)

data class LegalPagesReport(val violations: List<LegalViolation>) {
    /** Placeholders are a tracked legal debt, not a structural failure. */
    val structureViolations: List<LegalViolation> get() = violations.filterNot { it.kind == LegalPagesGuard.PLACEHOLDER }

    val placeholders: List<LegalViolation> get() = violations.filter { it.kind == LegalPagesGuard.PLACEHOLDER }

    val isSuccess: Boolean get() = structureViolations.isEmpty()
}
