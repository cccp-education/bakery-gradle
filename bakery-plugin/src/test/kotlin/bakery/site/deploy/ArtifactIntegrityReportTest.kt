package bakery.site.deploy

import bakery.i18n.audit.ArtifactIntegrityEntry
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SS-7-7 — the artifact-integrity report counts the published artifact and stays
 * deterministic (no timestamp, sorted kinds and languages).
 */
class ArtifactIntegrityReportTest {
    private val entries =
        listOf(
            ArtifactIntegrityEntry("en", "2026/b.adoc", "toc-macro-lost"),
            ArtifactIntegrityEntry("en", "2026/a.adoc", "toc-macro-lost"),
            ArtifactIntegrityEntry("ar", "2026/c.adoc", "wrong-script"),
        )

    @Test
    fun `the report counts every defect and routes its owner`() {
        val report = ArtifactIntegrityReport.render(entries, "example.site")

        assertTrue(report.contains("= Artifact integrity — example.site"))
        assertTrue(report.contains("Total defects: 3"))
        assertTrue(report.contains("| `toc-macro-lost` | 2 | document"))
        assertTrue(report.contains("| `wrong-script` | 1 | document"))
        assertTrue(report.contains("=== en"))
        assertTrue(report.contains("=== ar"))
    }

    @Test
    fun `the report carries no timestamp`() {
        val report = ArtifactIntegrityReport.render(entries, "example.site")

        assertFalse(report.contains("2026-"))
    }
}
