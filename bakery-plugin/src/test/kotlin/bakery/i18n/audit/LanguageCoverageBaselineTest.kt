package bakery.i18n.audit

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-I18N-COVERAGE US-4 / SS-7-7 — the documented coverage baseline: parse,
 * per-language permission, progress-monotonic render, and the absent-file
 * semantics (complete corpus).
 */
class LanguageCoverageBaselineTest {
    @Test
    fun `parse and render round-trip deterministically`() {
        val text = "el|b.adoc,a.adoc\nko|2026/0001.adoc\n# comment\n"

        val baseline = LanguageCoverageBaseline.parse(text)

        assertThat(baseline.knownMissing("el")).containsExactlyInAnyOrder("a.adoc", "b.adoc")
        assertThat(baseline.knownMissing("ko")).containsExactly("2026/0001.adoc")
        assertThat(baseline.knownMissing("fr")).isEmpty()
        assertThat(baseline.incompleteLanguages()).containsExactlyInAnyOrder("el", "ko")
        assertThat(baseline.isIncomplete("el")).isTrue
        assertThat(baseline.isIncomplete("fr")).isFalse

        val coverage =
            listOf(
                LanguageCoverage("el", total = 2, present = 0, missing = listOf("b.adoc", "a.adoc")),
                LanguageCoverage("ko", total = 2, present = 1, missing = listOf("2026/0001.adoc")),
                LanguageCoverage("fr", total = 2, present = 2, missing = emptyList()),
            )
        assertThat(LanguageCoverageBaseline.render(coverage))
            .isEqualTo("el|a.adoc,b.adoc\nko|2026/0001.adoc\n")
    }

    @Test
    fun `ignores malformed lines`() {
        assertThat(LanguageCoverageBaseline.parse("").entries()).isEmpty()
        assertThat(LanguageCoverageBaseline.parse("garbage\n|a.adoc\nen|\n").entries()).isEmpty()
    }

    @Test
    fun `an absent file is an empty baseline`(
        @TempDir root: File,
    ) {
        assertThat(LanguageCoverageBaseline.read(root.resolve("missing.txt")).entries()).isEmpty()
    }

    @Test
    fun `an absent resource is an empty baseline`() {
        assertThat(LanguageCoverageBaseline.load("no/such/coverage-baseline.txt").entries()).isEmpty()
    }

    @Test
    fun `a data file is read verbatim`(
        @TempDir root: File,
    ) {
        val file = root.resolve("language-coverage-baseline.txt")
        file.writeText("ru|pilot-batch/0003.adoc\n")

        assertThat(LanguageCoverageBaseline.read(file).knownMissing("ru"))
            .containsExactly("pilot-batch/0003.adoc")
    }
}
