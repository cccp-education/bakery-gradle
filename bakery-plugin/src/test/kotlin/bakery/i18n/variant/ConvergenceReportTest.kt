package bakery.i18n.variant

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CHE-I18N-TREE (GBL-010) — the convergence report aggregates the on-disk work
 * state (PENDING blocks/files + broken diagrams) per language. Extracted from the
 * cheroliv.com site (S-120) so the mechanic lives once in bakery (N2).
 */
class ConvergenceReportTest {
    private fun site(): File =
        Files.createTempDirectory("bakery-convergence").toFile().also {
            it.resolve("jbake/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/.bakery-block-checksums/content/blog").mkdirs()
        }

    private fun layout(site: File): VariantLayout = VariantLayout(site.resolve("jbake"))

    @Test
    fun `counts pending blocks files and broken diagrams`() {
        val site = site()
        val rel = "blog/0001.adoc"
        site
            .resolve("jbake/content/$rel")
            .writeText("= A\n\n[plantuml,x,svg]\n----\n@startuml\nrectangle \"Valid\\nLabel\" as A\n@enduml\n----\n")
        site
            .resolve("jbake/i18n/de/content/$rel")
            .writeText("= A\n\n[plantuml,x,svg]\n----\n@startuml\nrectangle \"Broken\nLabel\" as A\n@enduml\n----\n")
        site
            .resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
            .writeText("0=aaa:TRANSLATED\n1=bbb:PENDING\n")

        val convergence = ConvergenceReport.ofLanguage(layout(site), "de")

        assertEquals(1, convergence.pendingBlocks)
        assertEquals(1, convergence.pendingFiles)
        assertEquals(1, convergence.brokenDiagramFiles)
        assertFalse(convergence.converged)
    }

    @Test
    fun `a converged language reports zeros`() {
        val site = site()
        val rel = "blog/0002.adoc"
        site.resolve("jbake/content/$rel").writeText("= A\n\nProse.\n")
        site.resolve("jbake/i18n/de/content/$rel").writeText("= A\n\nProse.\n")
        site
            .resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
            .writeText("0=aaa:TRANSLATED\n")

        val convergence = ConvergenceReport.ofLanguage(layout(site), "de")

        assertEquals(0, convergence.pendingBlocks)
        assertTrue(convergence.converged)
    }

    @Test
    fun `the aggregation enumerates the variant directories`() {
        val site = site()
        site.resolve("jbake/i18n/en/content/blog").mkdirs()
        site
            .resolve("jbake/i18n/en/.bakery-block-checksums/content/blog/x.checksums")
            .also { it.parentFile.mkdirs() }
            .writeText("0=aaa:PENDING\n")

        val languages = ConvergenceReport.of(layout(site)).map { it.language }

        assertEquals(listOf("de", "en"), languages)
    }

    @Test
    fun `the rendering is deterministic and reports the total`() {
        val site = site()
        site
            .resolve("jbake/i18n/de/.bakery-block-checksums/content/blog/x.checksums")
            .also { it.parentFile.mkdirs() }
            .writeText("0=aaa:PENDING\n1=bbb:PENDING\n")
        val report = ConvergenceReport.of(layout(site))

        assertEquals(
            ConvergenceReport.render(report, "example.org"),
            ConvergenceReport.render(report, "example.org"),
        )
        val rendered = ConvergenceReport.render(report, "example.org")
        assertTrue(rendered.contains("= Convergence i18n — example.org"))
        assertTrue(rendered.contains("Total PENDING : 2"))
    }
}
