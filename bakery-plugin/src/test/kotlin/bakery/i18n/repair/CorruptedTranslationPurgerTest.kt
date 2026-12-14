package bakery.i18n.repair

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — purging the frozen corruption work state.
 *
 * A corrupted article is *preserved* by the block checksums (the delta sees the
 * block as TRANSLATED), so re-running the batch never picks it up. The purger
 * removes the block-checksum file of every corrupted article — and only those —
 * so the next delta re-translates it while the healthy blocks stay untouched.
 */
class CorruptedTranslationPurgerTest {
    private fun tempSite(): File =
        Files.createTempDirectory("bakery-purge").toFile().also {
            it.resolve("jbake/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/content/blog").mkdirs()
            it.resolve("jbake/i18n/de/.bakery-block-checksums/content/blog").mkdirs()
        }

    private fun purger(site: File) = CorruptedTranslationPurger(VariantLayout(site.resolve("jbake")))

    @Test
    fun `the purger removes the block checksums of a corrupted article`() {
        val site = tempSite()
        val rel = "blog/0001_post.adoc"
        site.resolve("jbake/content/$rel").writeText("._Public cible :_\nDéveloppeurs Kotlin.")
        site.resolve("jbake/i18n/de/content/$rel").writeText("._Zielgruppe :_ ### Gradle Integration JBake can be integrated.")
        val checksum = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        checksum.writeText("0=abc:TRANSLATED")

        val purged = purger(site).purgeCorrupted("de")

        assertEquals(listOf(rel), purged)
        assertFalse(checksum.exists(), "The frozen block checksums must be removed so the delta re-translates")
    }

    @Test
    fun `the purger leaves a healthy article untouched`() {
        val site = tempSite()
        val rel = "blog/0002_post.adoc"
        site.resolve("jbake/content/$rel").writeText("Texte propre.")
        site.resolve("jbake/i18n/de/content/$rel").writeText("Sauberer Text.")
        val checksum = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$rel.checksums")
        checksum.writeText("0=abc:TRANSLATED")

        val purged = purger(site).purgeCorrupted("de")

        assertEquals(emptyList(), purged)
        assertTrue(checksum.exists(), "A healthy article must keep its work state")
    }

    @Test
    fun `the purger only touches the corrupted article among several`() {
        val site = tempSite()
        val healthy = "blog/0003_healthy.adoc"
        val corrupted = "blog/0004_corrupted.adoc"
        site.resolve("jbake/content/$healthy").writeText("Texte propre.")
        site.resolve("jbake/i18n/de/content/$healthy").writeText("Sauberer Text.")
        site.resolve("jbake/content/$corrupted").writeText("._Public cible :_\nDéveloppeurs Kotlin.")
        site.resolve("jbake/i18n/de/content/$corrupted").writeText("._Zielgruppe :_ ### Gradle Integration JBake can be integrated.")

        val healthyChecksum = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$healthy.checksums")
        healthyChecksum.writeText("0=abc:TRANSLATED")
        val corruptedChecksum = site.resolve("jbake/i18n/de/.bakery-block-checksums/content/$corrupted.checksums")
        corruptedChecksum.writeText("0=def:TRANSLATED")

        val purged = purger(site).purgeCorrupted("de")

        assertEquals(listOf(corrupted), purged)
        assertTrue(healthyChecksum.exists())
        assertFalse(corruptedChecksum.exists())
    }

    @Test
    fun `the purger is a no-op when the variant does not exist`() {
        val site = tempSite()

        val purged = purger(site).purgeCorrupted("ja")

        assertEquals(emptyList(), purged)
    }

    @Test
    fun `a corrupted template is rebuilt from its reference`() {
        val site = tempSite()
        val reference =
            site.resolve("jbake/templates/menu.thyme").also {
                it.parentFile.mkdirs()
                it.writeText("<span>Accueil</span>")
            }
        val target =
            site.resolve("jbake/i18n/de/templates/menu.thyme").also {
                it.parentFile.mkdirs()
                it.writeText("<span>(No output)</span>")
            }
        assertTrue(reference.isFile)

        val purged = purger(site).purgeCorruptedTemplates("de")

        assertEquals(listOf("menu.thyme"), purged)
        assertEquals("<span>Accueil</span>", target.readText())
    }
}
