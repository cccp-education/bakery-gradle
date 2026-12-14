package bakery.i18n.variant.reopen

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-REFUSAL-REPAIR (S-080) — the refusal eviction.
 *
 * The predicate is the artifact gate's own detector (differential), so a repaired
 * corpus and a measured corpus can never disagree.
 */
class RefusalReopenerTest {
    @Test
    fun `a variant carrying a refusal is selected`(
        @TempDir tempDir: File,
    ) {
        writeArticle(tempDir, "th", "Please provide the text you would like me to translate.")

        assertThat(RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).scan("th"))
            .containsExactly("blog/2026/0001_post.adoc")
    }

    @Test
    fun `a clean variant is never selected`(
        @TempDir tempDir: File,
    ) {
        writeArticle(tempDir, "th", "ข้อความที่แปลแล้ว")

        assertThat(RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).scan("th")).isEmpty()
    }

    @Test
    fun `a refusal quoted by the reference is not selected`(
        @TempDir tempDir: File,
    ) {
        val sentence = "The model answers: Please provide the text you would like me to translate."
        writeArticle(tempDir, "th", "translated", reference = sentence)

        assertThat(RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).scan("th")).isEmpty()
    }

    @Test
    fun `reopen pins the refusing block and evicts the file store`(
        @TempDir tempDir: File,
    ) {
        writeArticle(tempDir, "el", "Παρακαλώ δώστε μου το κείμενο")
        writeBlockStore(tempDir, "el", "content/blog/2026/0001_post.adoc.checksums")
        writeFileStore(tempDir, "el")

        val reopened = RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).reopen("el")

        assertThat(reopened).containsExactly("blog/2026/0001_post.adoc")
        val store = tempDir.resolve("jbake/i18n/el/.bakery-block-checksums/content/blog/2026/0001_post.adoc.checksums")
        assertThat(store).exists()
        assertThat(store.readText()).contains(":PENDING")
        assertThat(tempDir.resolve("jbake/i18n/el/.bakery-checksums.properties")).doesNotExist()
    }

    @Test
    fun `reopen keeps the healthy work state`(
        @TempDir tempDir: File,
    ) {
        writeArticle(tempDir, "de", "Bitte geben Sie den zu übersetzenden Text an")
        writeArticle(tempDir, "de", "Ein sauberer Absatz.", path = "blog/2026/0002_post.adoc")
        writeFileStore(tempDir, "de", "content/blog/2026/0001_post.adoc=h1", "content/blog/2026/0002_post.adoc=h2")

        RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).reopen("de")

        assertThat(tempDir.resolve("jbake/i18n/de/.bakery-checksums.properties").readText())
            .contains("content/blog/2026/0002_post.adoc=h2")
            .doesNotContain("0001_post")
    }

    @Test
    fun `an absent language is a no-op`(
        @TempDir tempDir: File,
    ) {
        assertThat(RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).scan("xx")).isEmpty()
        assertThat(RefusalReopener(VariantLayout(tempDir.resolve("jbake"))).reopen("xx")).isEmpty()
    }

    private fun writeArticle(
        root: File,
        language: String,
        variant: String,
        reference: String = "Un texte de référence.",
        path: String = "blog/2026/0001_post.adoc",
    ) {
        val ref = root.resolve("jbake/content/$path")
        ref.parentFile.mkdirs()
        ref.writeText("= Titre\n\n$reference\n")
        val translated = root.resolve("jbake/i18n/$language/content/$path")
        translated.parentFile.mkdirs()
        translated.writeText("= Titre\n\n$variant\n")
    }

    private fun writeBlockStore(
        root: File,
        language: String,
        entry: String,
    ) {
        val store = root.resolve("jbake/i18n/$language/.bakery-block-checksums/$entry")
        store.parentFile.mkdirs()
        store.writeText("TRANSLATED")
    }

    private fun writeFileStore(
        root: File,
        language: String,
        vararg entries: String,
    ) {
        root
            .resolve("jbake/i18n/$language/.bakery-checksums.properties")
            .writeText(entries.joinToString("\n") + "\n")
    }
}
