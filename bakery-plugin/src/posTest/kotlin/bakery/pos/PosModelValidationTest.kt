package bakery.pos

import bakery.site.structure.SiteStructureYaml
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * GBL-024 — the real POS site data must satisfy the fail-closed contract before
 * any guard runs. This test is the POS proof: it executes against the site tree
 * passed with `-PsiteProjectDir`.
 */
class PosModelValidationTest {
    @Test
    fun `the real POS site model satisfies the fail-closed contract`() {
        val siteRoot = File(System.getProperty("site.projectDir", ".")).absoluteFile
        val modelFile = siteRoot.resolve("site.model.yml")
        assumeTrue(modelFile.isFile, "no site.model.yml at ${modelFile.path}")

        val pos = SiteStructureYaml.parse(modelFile.readText()).pos
        assertThat(pos).isNotNull

        val violations = PosSpecValidator.validate(pos!!)
        assertThat(violations)
            .withFailMessage { "POS contract violations: $violations" }
            .isEmpty()
    }
}
