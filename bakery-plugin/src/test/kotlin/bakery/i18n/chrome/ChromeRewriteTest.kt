package bakery.i18n.chrome

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ChromeRewriteTest {
    // The anchor's first capturing group is the label (structural context is
    // non-capturing), exactly like the site slot definitions.
    private val homeAnchor = Regex("""<a[^>]*class="nav-link"[^>]*>([^<]*)</a>""")

    @Test
    fun `replaces a live label matched by its structural anchor`() {
        val template = """<a href="/" class="nav-link">Accueil</a>"""

        val result = ChromeRewrite.apply(template, listOf("home" to homeAnchor)) { "Home" }

        assertThat(result.output).isEqualTo("""<a href="/" class="nav-link">Home</a>""")
        assertThat(result.changedSlots).containsExactly("home")
    }

    @Test
    fun `never rewrites a commented out occurrence`() {
        val template = """<!-- <a href="/" class="nav-link">Accueil</a> --><a href="/" class="nav-link">Accueil</a>"""

        val result = ChromeRewrite.apply(template, listOf("home" to homeAnchor)) { "Home" }

        assertThat(result.output).contains("""<!-- <a href="/" class="nav-link">Accueil</a> -->""")
        assertThat(result.output).endsWith("""<a href="/" class="nav-link">Home</a>""")
    }

    @Test
    fun `a converged chrome is a byte identical no-op`() {
        val template = """<a href="/" class="nav-link">Home</a>"""

        val result = ChromeRewrite.apply(template, listOf("home" to homeAnchor)) { "Home" }

        assertThat(result.output).isEqualTo(template)
        assertThat(result.changedSlots).isEmpty()
    }

    @Test
    fun `the live mask excludes script and style bodies and comments`() {
        val template = """<p>live</p><script>hidden</script><!-- comment --><style>x</style>"""

        val live = ChromeRewrite.liveMask(template)

        val liveText =
            buildString {
                template.forEachIndexed { index, char -> if (live[index]) append(char) }
            }
        assertThat(liveText).contains("live")
        assertThat(liveText).doesNotContain("hidden")
        assertThat(liveText).doesNotContain("comment")
    }
}
