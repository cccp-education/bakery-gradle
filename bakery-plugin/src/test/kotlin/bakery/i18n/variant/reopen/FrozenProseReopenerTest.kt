package bakery.i18n.variant.reopen

import bakery.i18n.variant.VariantLayout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CHE-I18N-22 US-9 — reopening frozen French prose for re-translation.
 *
 * The DOC-TRANSLATE-RESILIENCE fix (cross-borough, S-063) prevents a *future*
 * LLM failure from being frozen as `TRANSLATED`. It does not reopen the
 * *historical* frozen blocks: the S-186/S-046 residues were stored `TRANSLATED`,
 * so the delta preserves them forever (measured: e.g. `id` is 100 % French while
 * its block store is entirely `TRANSLATED`). This enabler is the missing step —
 * it finds the variant articles that still carry a reference paragraph verbatim
 * and evicts them from **both** work-state stores, so the next delta
 * re-translates exactly those files (Ink Economy at file granularity).
 *
 * The rule mirrors [the reference-prose rule]
 * — prose-aware, so a technology list or a URL is never reported.
 */
class FrozenProseReopenerTest {
    private fun tempSite(): File =
        createTempDirectory("bakery-reopen").toFile().also {
            it.resolve("jbake/content/blog").mkdirs()
            it.resolve("jbake/i18n/id/content/blog").mkdirs()
            it.resolve("jbake/i18n/id/.bakery-block-checksums/content/blog").mkdirs()
        }

    @Test
    fun `an article that still carries a reference paragraph is reported frozen`() {
        val site = tempSite()
        val rel = "blog/0001_post.adoc"
        site.resolve("jbake/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")
        site.resolve("jbake/i18n/id/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")

        val frozen = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).scan("id")

        assertEquals(listOf(rel), frozen)
    }

    @Test
    fun `a genuinely translated article is never reported`() {
        val site = tempSite()
        val rel = "blog/0002_post.adoc"
        site.resolve("jbake/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")
        site.resolve("jbake/i18n/id/content/$rel").writeText("= Artikel saya\n\nHalo dunia, ini sebuah teks.")

        val frozen = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).scan("id")

        assertEquals(emptyList(), frozen)
    }

    @Test
    fun `reopening evicts both the file and the block work state`() {
        val site = tempSite()
        val rel = "blog/0003_post.adoc"
        site.resolve("jbake/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")
        site.resolve("jbake/i18n/id/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")

        val blockStore = site.resolve("jbake/i18n/id/.bakery-block-checksums/content/$rel.checksums")
        blockStore.writeText("0=abc:TRANSLATED")
        // The real file-level store keys carry the `content/` prefix (paths
        // relative to the bake root) — dogfooding S-064 caught the mismatch.
        val fileStore = site.resolve("jbake/i18n/id/.bakery-checksums.properties")
        fileStore.writeText("content/$rel=deadbeef\ncontent/blog/0009_other.adoc=cafebabe\n")

        val reopened = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).reopen("id")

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
        site.resolve("jbake/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")
        site.resolve("jbake/i18n/id/content/$rel").writeText("= Artikel saya\n\nHalo dunia, ini sebuah teks.")
        val blockStore = site.resolve("jbake/i18n/id/.bakery-block-checksums/content/$rel.checksums")
        blockStore.writeText("0=abc:TRANSLATED")

        val reopened = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).reopen("id")

        assertEquals(emptyList(), reopened)
        assertTrue(blockStore.exists(), "a healthy article must keep its work state")
    }

    @Test
    fun `reopening is a no-op when the variant does not exist`() {
        val site = tempSite()

        val reopened = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).reopen("ja")

        assertEquals(emptyList(), reopened)
    }

    /**
     * The reference tree carries never-deployed drafts (`content/draft`, a nested
     * `content/draft/draft`, `content/.well-known`). The translation pipeline
     * excludes them (Ink Economy); the reopener must agree, otherwise it would
     * schedule files the batch never translates (dogfooding S-064: the nested
     * `draft/draft` reference produced a stray target the batch then failed on).
     */
    @Test
    fun `a draft reference article is never reported even when frozen`() {
        val site = tempSite()
        site.resolve("jbake/content/draft/draft").mkdirs()
        site.resolve("jbake/i18n/id/content/draft/draft").mkdirs()
        val rel = "draft/draft/0088_post.adoc"
        site.resolve("jbake/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")
        site.resolve("jbake/i18n/id/content/$rel").writeText("= Mon article\n\nBonjour le monde, ceci est un texte.")

        val frozen = FrozenProseReopener(VariantLayout(site.resolve("jbake"))).scan("id")

        assertEquals(emptyList(), frozen)
    }
}

private fun createTempDirectory(prefix: String): java.nio.file.Path =
    java.nio.file.Files
        .createTempDirectory(prefix)
