package bakery.i18n.audit

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-MODELS US-9d-2 — the layout guard: no deployed draft, and the
 * forbidden legacy sidecar trees stay site data.
 */
class DraftExclusionAuditTest {
    @Test
    fun `a draft deployed under a variant is a violation`(
        @TempDir root: File,
    ) {
        val bake = root.resolve("jbake")
        bake.resolve("i18n/en/content/draft").mkdirs()
        bake.resolve("i18n/en/content/draft/wip.adoc").writeText("= WIP")

        val violations =
            DraftExclusionAudit.audit(VariantLayout(bake), listOf("fr", "en"), "fr")

        assertThat(violations)
            .containsExactly(AuditViolation(DraftExclusionAudit.DEPLOYED_DRAFT, "en/content/draft/wip.adoc"))
    }

    @Test
    fun `legacy trees are reported by name`(
        @TempDir root: File,
    ) {
        val legacy = root.resolve("i18n").apply { mkdirs() }

        val violations =
            DraftExclusionAudit.audit(
                layout = VariantLayout(root.resolve("jbake")),
                languages = listOf("fr"),
                referenceLanguage = "fr",
                legacyTrees = listOf(legacy),
            )

        assertThat(violations).containsExactly(AuditViolation(DraftExclusionAudit.LEGACY_TREE, "i18n"))
    }

    @Test
    fun `a clean tree carries no violation`(
        @TempDir root: File,
    ) {
        assertThat(
            DraftExclusionAudit.audit(
                VariantLayout(root.resolve("jbake")),
                listOf("fr", "en"),
                "fr",
            ),
        ).isEmpty()
    }
}
