package bakery.i18n.variant

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-BAKERY-EXTRACT US-7b — the work-state mechanics shared by the reopeners:
 * store paths, file-level eviction (with the `content/` key normalisation),
 * block-level eviction, and the three pinning modes (`diagram`, `pending`,
 * `neutralise`).
 */
class VariantWorkStateTest {
    private val article =
        """
        = Article

        Prose paragraph.

        [plantuml]
        ----
        @startuml
        Alice -> Bob: hello
        @enduml
        ----
        """.trimIndent()

    @Test
    fun `the stores live beside the variant tree`(
        @TempDir variant: File,
    ) {
        assertThat(VariantWorkState.fileStore(variant))
            .isEqualTo(variant.resolve(".bakery-checksums.properties"))
        assertThat(VariantWorkState.blockStore(variant, "blog/x.adoc"))
            .isEqualTo(variant.resolve(".bakery-block-checksums/content/blog/x.adoc.checksums"))
    }

    @Test
    fun `evicts the reopened entries and keeps the rest`(
        @TempDir variant: File,
    ) {
        VariantWorkState.fileStore(variant).writeText(
            "content/blog/a.adoc=aaa\ncontent/blog/b.adoc=bbb\ncontent/blog/c.adoc=ccc\n",
        )

        VariantWorkState.evictFileEntries(variant, setOf("blog/a.adoc", "blog/c.adoc"))

        assertThat(VariantWorkState.fileStore(variant).readText())
            .isEqualTo("content/blog/b.adoc=bbb\n")
    }

    @Test
    fun `deletes the file store when nothing remains`(
        @TempDir variant: File,
    ) {
        VariantWorkState.fileStore(variant).writeText("content/blog/a.adoc=aaa\n")

        VariantWorkState.evictFileEntries(variant, setOf("blog/a.adoc"))

        assertThat(VariantWorkState.fileStore(variant)).doesNotExist()
    }

    @Test
    fun `a missing file store is a no-op`(
        @TempDir variant: File,
    ) {
        VariantWorkState.evictFileEntries(variant, setOf("blog/a.adoc"))

        assertThat(VariantWorkState.fileStore(variant)).doesNotExist()
    }

    @Test
    fun `evicts only the targeted block store`(
        @TempDir variant: File,
    ) {
        val target = VariantWorkState.blockStore(variant, "blog/a.adoc")
        val other = VariantWorkState.blockStore(variant, "blog/b.adoc")
        target.parentFile.mkdirs()
        target.writeText("0=hash:TRANSLATED\n")
        other.writeText("0=hash:TRANSLATED\n")

        VariantWorkState.evictBlockStore(variant, "blog/a.adoc")

        assertThat(target).doesNotExist()
        assertThat(other).exists()
    }

    @Test
    fun `pin diagram blocks leaves the prose translated`(
        @TempDir variant: File,
    ) {
        VariantWorkState.pinDiagramBlocks(variant, "blog/a.adoc", article)

        val lines = VariantWorkState.blockStore(variant, "blog/a.adoc").readLines()
        val diagram = lines.single { it.endsWith(":PENDING") }
        assertThat(diagram.substringBefore("=")).isEqualTo("1")
        assertThat(lines.filter { it.endsWith(":TRANSLATED") }).hasSize(1)
    }

    @Test
    fun `pin pending blocks honours the given indices`(
        @TempDir variant: File,
    ) {
        VariantWorkState.pinPending(variant, "blog/a.adoc", article, setOf(0))

        val lines = VariantWorkState.blockStore(variant, "blog/a.adoc").readLines()

        assertThat(lines.single { it.endsWith(":PENDING") }.substringBefore("=")).isEqualTo("0")
        assertThat(lines.filter { it.endsWith(":TRANSLATED") }).hasSize(1)
    }

    @Test
    fun `neutralise writes every block translated`(
        @TempDir variant: File,
    ) {
        VariantWorkState.pinDiagramBlocks(variant, "blog/a.adoc", article)

        VariantWorkState.neutralise(variant, "blog/a.adoc", article)

        val lines = VariantWorkState.blockStore(variant, "blog/a.adoc").readLines()
        assertThat(lines).isNotEmpty
        assertThat(lines).allMatch { it.endsWith(":TRANSLATED") }
    }

    @Test
    fun `the pipeline exclusions are the defaults`() {
        assertThat(VariantWorkState.isExcluded("draft/x.adoc")).isTrue
        assertThat(VariantWorkState.isExcluded(".well-known/x.adoc")).isTrue
        assertThat(VariantWorkState.isExcluded("blog/x.adoc")).isFalse
        assertThat(VariantWorkState.isExcluded("drafting/x.adoc")).isFalse
        assertThat(VariantWorkState.isExcluded("private/x.adoc", listOf("private"))).isTrue
    }
}
