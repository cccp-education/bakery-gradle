package bakery.pos.deploy

import bakery.pos.BrandSpec
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the brand book guard (EPIC T-BRAND US-2', S-083).
 *
 * `BRAND.adoc` is the single EAGER reference for the identity (palette, sources,
 * derivation, guards, invariants). The guard locks the documented values to the
 * product (stylesheet, derivation tool, vector source) and to the guards it names.
 * The brand values are the site data (`site.model.yml` `pos.brand`), so the test
 * builds its fixture from `PosSiteData.posSpec().brand`.
 */
@Tag("site")
class BrandBookGuardTest {
    private val projectDir: File = PosSiteData.siteDir()
    private val brand: BrandSpec = PosSiteData.posSpec().brand

    @Test
    fun `the shipped brand book passes the guard`() {
        val report = BrandBookGuard().verify(projectDir)
        assertThat(report.violations)
            .withFailMessage("Unexpected brand book violations: ${report.violations}")
            .isEmpty()
    }

    @Test
    fun `a missing brand book is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.brandBook).delete()

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_BRAND_BOOK }
        temp.deleteRecursively()
    }

    @Test
    fun `a brand book missing a documented anchor is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.brandBook).writeText(brandBookDocument().replace("${brand.docAnchors.last()}\n", ""))

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_DOC_ANCHOR }
        temp.deleteRecursively()
    }

    @Test
    fun `an agent not pointing at the brand book is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.agentFile).writeText("= Configuration du Projet\n")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.AGENT_NOT_REFERENCING }
        temp.deleteRecursively()
    }

    @Test
    fun `a palette token whose value drifted from the stylesheet is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.stylesheet).writeText(
            """
            :root {
              --navy:       #000000;
              --navy-dark:  #0f1b33;
              --amber:      #d97706;
            }
            .brand-mark { width: 50px; height: 50px; }
            """.trimIndent(),
        )

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.PALETTE_VALUE_DRIFT }
        temp.deleteRecursively()
    }

    @Test
    fun `a derivation tool missing a geometry invariant is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.derivationTool).writeText("MENU=\"#0f1b33\"\nNAVY=\"#16213e\"\n")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_GEOMETRY_INVARIANT }
        temp.deleteRecursively()
    }

    @Test
    fun `a served asset carrying a c2pa manifest is reported`() {
        val temp = compliantTree()
        temp
            .resolve(brand.servedAssets.first())
            .writeText("""<svg xmlns="http://www.w3.org/2000/svg"><c2pa:manifest>stub</c2pa:manifest></svg>""")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.C2PA_IN_SERVED_ASSET }
        temp.deleteRecursively()
    }

    @Test
    fun `a missing vector source of truth is reported`() {
        val temp = compliantTree()
        temp.resolve(brand.sourceAsset).delete()

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_SOURCE_OF_TRUTH }
        temp.deleteRecursively()
    }

    @Test
    fun `a missing project directory is reported`() {
        val temp = File(System.getProperty("java.io.tmpdir"), "brand-book-${System.nanoTime()}/absent")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations.map { it.kind })
            .containsExactly(BrandBookGuard.MISSING_DIRECTORY)
    }

    /**
     * A pristine tree that satisfies every contract, so each scenario can mutate
     * exactly one fact and assert it is the one reported.
     */
    private fun compliantTree(): File =
        File(System.getProperty("java.io.tmpdir"), "brand-book-${System.nanoTime()}").apply {
            mkdirs()
            resolve(brand.brandBook).writeText(brandBookDocument())
            resolve(brand.agentFile).writeText("= Configuration du Projet\n\nVoir `${brand.brandBook}` pour l'identité.\n")
            resolve(brand.stylesheet).apply {
                parentFile.mkdirs()
                writeText(
                    buildString {
                        appendLine(":root {")
                        brand.palette.forEach { (token, value) -> appendLine("  $token: $value;") }
                        appendLine("}")
                        appendLine(".brand-mark { width: 50px; height: 50px; object-fit: contain; }")
                    },
                )
            }
            resolve(brand.derivationTool).apply {
                parentFile.mkdirs()
                writeText(
                    buildString {
                        appendLine("# derivation tool")
                        brand.toolPaletteValues.forEach { appendLine("VALUE=\"$it\"") }
                        brand.geometryInvariants.forEach { appendLine("# $it") }
                    },
                )
            }
            resolve(brand.sourceAsset).apply {
                parentFile.mkdirs()
                writeText(
                    """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1002 1062">""" +
                        """<metadata><c2pa:manifest>stub</c2pa:manifest></metadata>""" +
                        """<path fill="#0F2E3F" d="M0,0"/></svg>""",
                )
            }
            brand.servedAssets.forEach { asset ->
                resolve(asset).apply {
                    parentFile.mkdirs()
                    writeText("""<svg xmlns="http://www.w3.org/2000/svg"><path fill="#0F2E3F" d="M0,0"/></svg>""")
                }
            }
        }

    private fun brandBookDocument(): String =
        buildString {
            appendLine("= BRAND")
            appendLine()
            brand.docAnchors.forEach { appendLine(it) }
            appendLine()
            brand.palette.forEach { (token, value) -> append("$token $value · ") }
            appendLine()
            brand.toolPaletteValues.forEach { appendLine(it) }
            brand.geometryTokens.forEach { appendLine(it) }
            brand.sourceAsset.let { appendLine(it) }
            brand.derivationTool.let { appendLine(it) }
            brand.identityGuards.forEach { appendLine(it) }
        }
}
