package bakery.pos

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/**
 * GBL-025 — the POS proof that does not need the private `office` tree must stay
 * wired. The Gradle task exists, points at the published `site-pos` scaffold and
 * is run by the CI workflow; a silent removal would be a false green.
 */
class PosFixtureCiContractTest {
    private val repoRoot: File =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .first { it.resolve(".github/workflows/test.yml").isFile }

    @Test
    fun `the CI workflow runs the POS fixture task`() {
        assertThat(repoRoot.resolve(".github/workflows/test.yml").readText())
            .describedAs("test.yml must run the POS fixture proof")
            .contains("posFixtureTest")
    }

    @Test
    fun `the build registers the POS fixture task on the published scaffold`() {
        val build = repoRoot.resolve("bakery-plugin/build.gradle.kts").readText()

        assertThat(build)
            .describedAs("the POS fixture task must exist")
            .contains("tasks.register<Test>(\"posFixtureTest\")")
        assertThat(build)
            .describedAs("the fixture must be the published site-pos resource")
            .contains("src/main/resources/site-pos")
    }
}
