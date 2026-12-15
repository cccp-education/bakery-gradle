package bakery.verify

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * SS-7-5 — the baked variant output contract: expected HTML derives from the
 * reference `.adoc` tree (drafts and non-deployed subtrees excluded), and a
 * non-ASCII path is matched under its percent-encoded baked name.
 */
class BakedVariantOutputTest {
    @TempDir
    lateinit var dir: File

    private fun write(
        relative: String,
        text: String,
    ) {
        dir.resolve(relative).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    @Test
    fun `expected pages derive html from adoc, excluding drafts and well-known`() {
        write("ref/index.adoc", "= Home\n")
        write("ref/blog/post.adoc", "= Post\n")
        write("ref/draft/hidden.adoc", "= Draft\n")
        write("ref/.well-known/x.adoc", "= X\n")
        write("ref/status-draft.adoc", ":jbake-status: draft\n= Drafted\n")

        val expected = BakedVariantOutput.expectedPages(dir.resolve("ref"))

        assertThat(expected).containsExactly("blog/post.html", "index.html")
    }

    @Test
    fun `missing reports the pages absent from the baked language`() {
        write("ref/index.adoc", "= Home\n")
        write("ref/blog/post.adoc", "= Post\n")
        write("bake/en/index.html", "<html/>")
        val expected = BakedVariantOutput.expectedPages(dir.resolve("ref"))

        val missing = BakedVariantOutput.missing(dir.resolve("bake"), "en", expected)

        assertThat(missing).containsExactly("blog/post.html")
    }

    @Test
    fun `a percent-encoded baked path is matched, not reported missing`() {
        write("ref/répertoires/x.adoc", "= R\n")
        write("bake/en/r%C3%A9pertoires/x.html", "<html/>")
        val expected = BakedVariantOutput.expectedPages(dir.resolve("ref"))

        assertThat(BakedVariantOutput.missing(dir.resolve("bake"), "en", expected)).isEmpty()
    }
}
