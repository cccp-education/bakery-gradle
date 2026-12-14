package bakery.i18n.variant.reopen

import bakery.i18n.variant.PlantumlBlockLocator
import bakery.i18n.variant.VariantLayout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CHE-DIAGRAM D2 (GBL-010 branche B) — reopening frozen broken diagrams.
 *
 * The delta preserves a byte-unchanged variant whose blocks are `TRANSLATED`, so
 * the 464 variants that carry a real newline inside a PlantUML label never
 * converge. This enabler is the missing step: it finds those variants and evicts
 * them from **both** work-state stores, so the next delta re-translates (and,
 * through the plantuml leaf, re-corrects) exactly them.
 *
 * The rule mirrors [BrokenPlantumlBlock] — scoped to the
 * `[plantuml]` block body, so a wrapped paragraph is never reported.
 */
class BrokenDiagramReopenerTest {
    private fun tempSite(): File =
        createTempDirectory("cheroliv-broken").toFile().also {
            it.resolve("jbake/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/.bakery-block-checksums/content/blog").mkdirs()
        }

    private val brokenArticle =
        """= Mon article

[plantuml,stack,svg]
----
@startuml
rectangle "vibe coding CLI
Open source, frei" as CLI
@enduml
----
"""

    private val healthyArticle =
        """= Mein Artikel

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI\nOpen Source, frei" as CLI
@enduml
----
"""

    @Test
    fun `an article whose variant carries a broken label is reported`() {
        val site = tempSite()
        val rel = "blog/0001_post.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(brokenArticle)

        val broken = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).scan("de")

        assertEquals(listOf(rel), broken)
    }

    @Test
    fun `a genuinely translated article is never reported`() {
        val site = tempSite()
        val rel = "blog/0002_post.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(healthyArticle)

        val broken = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).scan("de")

        assertEquals(emptyList(), broken)
    }

    @Test
    fun `reopening evicts both the file and the block work state`() {
        val site = tempSite()
        val rel = "blog/0003_post.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(brokenArticle)

        val blockStore = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        blockStore.writeText("0=abc:TRANSLATED")
        val fileStore = site.resolve("jbake/i18n/de/.bakery-checksums.properties")
        fileStore.writeText("content/$rel=deadbeef\ncontent/blog/0009_other.adoc=cafebabe\n")

        val reopened = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopen("de")

        assertEquals(listOf(rel), reopened)
        assertFalse(blockStore.exists(), "the frozen block state must be removed")
        val remaining = fileStore.readText()
        assertFalse(remaining.contains(rel), "the file-level entry must be evicted so the delta re-translates it")
        assertTrue(
            remaining.contains("content/blog/0009_other.adoc=cafebabe"),
            "a healthy file keeps its work state",
        )
    }

    @Test
    fun `reopening leaves a healthy article untouched`() {
        val site = tempSite()
        val rel = "blog/0004_healthy.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(healthyArticle)
        val blockStore = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        blockStore.writeText("0=abc:TRANSLATED")

        val reopened = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopen("de")

        assertEquals(emptyList(), reopened)
        assertTrue(blockStore.exists(), "a healthy article must keep its work state")
    }

    @Test
    fun `reopening is a no-op when the variant does not exist`() {
        val site = tempSite()

        val reopened = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopen("ja")

        assertEquals(emptyList(), reopened)
    }

    @Test
    fun `a draft reference article is never reported even when broken`() {
        val site = tempSite()
        site.resolve("jbake/content/draft/draft").mkdirs()
        site.resolve("jbake/i18n/de/content/draft/draft").mkdirs()
        val rel = "draft/draft/0088_post.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(brokenArticle)

        val broken = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).scan("de")

        assertEquals(emptyList(), broken)
    }

    @Test
    fun `surgical reopening marks only the plantuml block pending and keeps the prose and the file store`() {
        val site = tempSite()
        val rel = "blog/0005_surgical.adoc"
        val source =
            """= Mon article

Un paragraphe de prose.

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI\nOpen Source, frei" as CLI
@enduml
----
"""
        val broken =
            """= Mon article

Un paragraphe de prose.

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI
Open Source, frei" as CLI
@enduml
----
"""
        site.resolve("jbake/content/$rel").writeText(source)
        site.resolve("jbake/i18n/de/content/$rel").writeText(broken)

        val diagramIndex = PlantumlBlockLocator.indicesIn(source).single()
        val fileStore = site.resolve("jbake/i18n/de/.bakery-checksums.properties")
        fileStore.writeText("content/$rel=deadbeef\n")

        val reopened = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopenBlocks("de")

        assertEquals(listOf(rel), reopened)
        val store = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        val lines = store.readText().lines().filter { it.isNotBlank() }
        assertTrue(
            lines.any { it.startsWith("$diagramIndex=") && it.endsWith(":PENDING") },
            "the diagram block must be PENDING: $lines",
        )
        assertTrue(lines.any { it.endsWith(":TRANSLATED") }, "the prose block must stay TRANSLATED: $lines")
        assertTrue(
            fileStore.readText().contains("content/$rel=deadbeef"),
            "the file-level store must stay intact in surgical mode",
        )
    }

    @Test
    fun `surgical reopening leaves a healthy article untouched`() {
        val site = tempSite()
        val rel = "blog/0006_surgical_healthy.adoc"
        site.resolve("jbake/content/$rel").writeText(healthyArticle)
        site.resolve("jbake/i18n/de/content/$rel").writeText(healthyArticle)

        val reopened = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopenBlocks("de")

        assertEquals(emptyList(), reopened)
        val store = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        assertFalse(store.exists(), "a healthy article must not get a synthetic store")
    }

    @Test
    fun `a structurally divergent broken article is neutralised never pinned pending`() {
        val site = tempSite()
        val rel = "blog/0007_divergent.adoc"
        val source =
            """= Mon article

Un paragraphe de prose.

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI\nOpen Source, frei" as CLI
@enduml
----
"""
        // The variant lost the prose block AND broke the label: the delta aligns
        // by index, so a PENDING here would be stuck forever (measured vi/0089).
        val divergentBroken =
            """= Mon article

[plantuml,stack,svg]
----
@startuml
rectangle "Vibe-Coding-CLI
Open Source, frei" as CLI
@enduml
----
"""
        site.resolve("jbake/content/$rel").writeText(source)
        site.resolve("jbake/i18n/de/content/$rel").writeText(divergentBroken)

        val result = BrokenDiagramReopener(VariantLayout(site.resolve("jbake"))).reopenBlockState("de")

        assertEquals(listOf(rel), result.neutralised)
        assertEquals(emptyList(), result.reopened)
        val store = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        val lines = store.readText().lines().filter { it.isNotBlank() }
        assertTrue(lines.isNotEmpty(), "the neutral state must be written: $lines")
        assertTrue(lines.all { it.endsWith(":TRANSLATED") }, "no PENDING on a divergent article: $lines")
    }
}

private fun createTempDirectory(prefix: String): java.nio.file.Path =
    java.nio.file.Files
        .createTempDirectory(prefix)
