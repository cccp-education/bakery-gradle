package bakery.verify

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** SS-7-5 — the known-degradation baseline parser and the new-findings filter. */
class BakedDiagramBaselineTest {
    @Test
    fun `entries ignore comments and blanks`() {
        val baseline = BakedDiagramBaseline.entries("# known debt\nen/a.html\n\nar/b.html  # trailing\n")

        assertThat(baseline).containsExactlyInAnyOrder("en/a.html", "ar/b.html")
    }

    @Test
    fun `new findings exclude the baselined ones, order preserved`() {
        val findings = listOf("en/a.html", "en/new.html", "ar/b.html")

        val fresh = BakedDiagramBaseline.newFindings(findings, setOf("en/a.html", "ar/b.html"))

        assertThat(fresh).containsExactly("en/new.html")
    }
}
