package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class LegalPagesGuardTest {
    @Test
    @Tag("site")
    fun `the real site exposes complete legal pages`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val report = LegalPagesGuard().verify(projectDir)

        assertThat(report.structureViolations)
            .withFailMessage("Legal structure violations: ${report.structureViolations}")
            .isEmpty()
        // Placeholders are legal facts owned by the pilot: reported, not fatal.
        println("LEGAL PLACEHOLDERS (pilot debt): ${report.placeholders.map { it.detail }}")
    }

    @Test
    fun `a complete fixture has no structural violation`() {
        assertThat(LegalPagesGuard().verify(baseProject(withPlaceholder = false)).isSuccess).isTrue
    }

    @Test
    fun `a missing page, section or footer link is refused`() {
        val missingPage = baseProject(withPlaceholder = false)
        File(missingPage, "jbake/content/cgv.adoc").delete()
        assertThat(LegalPagesGuard().verify(missingPage).violations.map { it.kind })
            .contains(LegalPagesGuard.MISSING_PAGE)

        val missingSection = baseProject(withPlaceholder = false)
        File(missingSection, "jbake/content/legal.adoc")
            .writeText(legal().replace("Hébergeur", "Hôte"))
        assertThat(LegalPagesGuard().verify(missingSection).violations.map { it.kind })
            .contains(LegalPagesGuard.MISSING_SECTION)

        val missingLink = baseProject(withPlaceholder = false)
        File(missingLink, LegalPagesGuard.FOOTER_MODULE)
            .writeText(footer().replace("href=\"cgv.html\"", "href=\"cgv-missing.html\""))
        assertThat(LegalPagesGuard().verify(missingLink).violations.map { it.kind })
            .contains(LegalPagesGuard.MISSING_FOOTER_LINK)
    }

    @Test
    fun `a placeholder is reported as a tracked debt, not a structural failure`() {
        val report = LegalPagesGuard().verify(baseProject(withPlaceholder = true))

        assertThat(report.isSuccess).isTrue
        assertThat(report.placeholders.map { it.detail }).contains("jbake/content/legal.adoc")
    }

    @Test
    fun `a certification claim is refused`() {
        val project = baseProject(withPlaceholder = false)
        File(project, "jbake/content/legal.adoc").writeText(legal() + "\nNous sommes certifiés Qualiopi.\n")

        assertThat(LegalPagesGuard().verify(project).violations.map { it.kind })
            .contains(LegalPagesGuard.FALSE_CERTIFICATION)
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(withPlaceholder: Boolean): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-legal-${System.nanoTime()}")
        File(dir, "jbake/content").mkdirs()
        File(dir, "maquette/js").mkdirs()
        File(dir, "jbake/content/legal.adoc").writeText(legal(withPlaceholder))
        File(dir, "jbake/content/cgv.adoc").writeText(cgv())
        File(dir, "jbake/content/confidentialite.adoc").writeText(privacy())
        File(dir, LegalPagesGuard.FOOTER_MODULE).writeText(footer())
        return dir
    }

    private fun legal(withPlaceholder: Boolean = false): String =
        """
        == Éditeur du site
        Raison sociale : ${if (withPlaceholder) "[À COMPLÉTER : raison sociale]" else "ACME SAS"}
        == Directeur de la publication
        == Hébergeur
        GitHub Pages.
        """.trimIndent()

    private fun cgv(): String =
        """
        == Prix
        == Droit de rétractation
        == Droit applicable
        """.trimIndent()

    private fun privacy(): String =
        """
        == Responsable du traitement
        == Données traitées
        == Vos droits
        """.trimIndent()

    private fun footer(): String =
        """
        <a href="legal.html">Mentions légales</a> · <a href="cgv.html">CGV</a> ·
        <a href="confidentialite.html">Confidentialité</a>
        """.trimIndent()
}
