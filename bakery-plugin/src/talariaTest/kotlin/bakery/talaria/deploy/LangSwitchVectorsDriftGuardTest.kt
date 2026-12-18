package bakery.talaria.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

/**
 * BKY-LANG-NAV-7 — the shared vectors must not fork.
 *
 * The site carries a pinned copy of `bakery/langswitch/lang-switch-path-vectors.json`
 * so its own CI replays the anti split-brain vectors without a `foundry/`
 * checkout. A pinned copy is only safe while it is *proved identical*: this guard
 * compares the pinned bytes to the bakery source whenever that source is
 * reachable. When the workspace is absent (CI on a lone site checkout) the guard
 * skips rather than lying green.
 */
class LangSwitchVectorsDriftGuardTest {
    @Test
    fun `the pinned vectors stay byte-identical to the bakery source`() {
        val source = LangSwitchVectors.bakerySourceFile()
        assumeTrue(source != null) { "bakery vectors source not reachable — drift guard skipped" }
        val bakerySource = requireNotNull(source)

        assertThat(LangSwitchVectors.rawBytes())
            .withFailMessage(
                "The site's pinned language-switch vectors drifted from the bakery source " +
                    "(${bakerySource.absolutePath}). Re-copy the canonical file: the two hosts MUST " +
                    "replay the same fixture (D3 anti split-brain).",
            ).isEqualTo(bakerySource.readBytes())
    }

    @Test
    fun `the shared fixture stays populated with the expected shape`() {
        val vectors = LangSwitchVectors.load()

        assertThat(vectors).hasSizeGreaterThanOrEqualTo(10)
        assertThat(LangSwitchVectors.defaultLanguage()).isEqualTo("fr")
        assertThat(vectors.map { it.name }).doesNotHaveDuplicates()
    }
}
