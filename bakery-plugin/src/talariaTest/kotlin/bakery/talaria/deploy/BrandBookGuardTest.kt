package bakery.talaria.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Unit contract of the brand book guard (EPIC T-BRAND US-2', S-083).
 *
 * `BRAND.adoc` is the single EAGER reference for the identity (palette, sources,
 * derivation, guards, invariants) that the cadrage S-081 (C-6/C-7) found scattered
 * across four sessions. A document that nothing audits drifts: this guard locks the
 * documented values to the product (`maquette/css/style.css`, the derivation tool,
 * the vector source) and to the guards it names — the ABIDJAN `WorkspaceBom` /
 * graphify D5-RACE pattern applied to the brand.
 */
class BrandBookGuardTest {
    private val projectDir: File = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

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
        temp.resolve(BrandBookGuard.BRAND_BOOK).delete()

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_BRAND_BOOK }
        temp.deleteRecursively()
    }

    @Test
    fun `a brand book missing a documented anchor is reported`() {
        val temp = compliantTree()
        temp.resolve(BrandBookGuard.BRAND_BOOK).writeText(brandBookDocument().replace("== Gardes\n", ""))

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_DOC_ANCHOR }
        temp.deleteRecursively()
    }

    @Test
    fun `an agent not pointing at the brand book is reported`() {
        val temp = compliantTree()
        temp.resolve(BrandBookGuard.AGENT_FILE).writeText("= Configuration du Projet\n")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.AGENT_NOT_REFERENCING }
        temp.deleteRecursively()
    }

    @Test
    fun `a palette token whose value drifted from the stylesheet is reported`() {
        val temp = compliantTree()
        temp.resolve("maquette/css/style.css").writeText(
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
        temp
            .resolve(BrandBookGuard.DERIVATION_TOOL)
            .writeText("MENU=\"#0f1b33\"\nNAVY=\"#16213e\"\nMARINE=\"#0F2E3F\"\nCREAM=\"#fcf9f0\"\n")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.MISSING_GEOMETRY_INVARIANT }
        temp.deleteRecursively()
    }

    @Test
    fun `a served asset carrying a c2pa manifest is reported`() {
        val temp = compliantTree()
        temp
            .resolve("maquette/img/favicon.svg")
            .writeText("""<svg xmlns="http://www.w3.org/2000/svg"><c2pa:manifest>stub</c2pa:manifest></svg>""")

        val report = BrandBookGuard().verify(temp)

        assertThat(report.violations).anyMatch { it.kind == BrandBookGuard.C2PA_IN_SERVED_ASSET }
        temp.deleteRecursively()
    }

    @Test
    fun `a missing vector source of truth is reported`() {
        val temp = compliantTree()
        temp.resolve(BrandBookGuard.MARINE_SOURCE).delete()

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
            // BRAND.adoc / AGENT.adoc live at the tree root; create the directory
            // before writing them (a File write does not create parent dirs) — a
            // latent failure since S-083, surfaced the first time CI ran the suite.
            mkdirs()
            resolve(BrandBookGuard.BRAND_BOOK).writeText(brandBookDocument())
            resolve(BrandBookGuard.AGENT_FILE).writeText(
                "= Configuration du Projet\n\nVoir `BRAND.adoc` pour l'identité.\n",
            )
            resolve("maquette/css").mkdirs()
            resolve("maquette/css/style.css").writeText(
                """
                :root {
                  --navy:       #16213e;
                  --navy-dark:  #0f1b33;
                  --amber:      #d97706;
                }
                .brand-mark { width: 50px; height: 50px; object-fit: contain; }
                """.trimIndent(),
            )
            resolve(BrandBookGuard.DERIVATION_TOOL).apply {
                parentFile.mkdirs()
                writeText(
                    """
                    # generate-favicon-sandal2.sh
                    MENU="#0f1b33"
                    NAVY="#16213e"
                    MARINE="#0F2E3F"
                    CREAM="#fcf9f0"
                    local r=$(( size * 22 / 100 ))
                    convert \( "${'$'}src" -resize $(( size * 90 / 100 ))x$(( size * 90 / 100 )) \)
                    """.trimIndent(),
                )
            }
            resolve(BrandBookGuard.MARINE_SOURCE).apply {
                parentFile.mkdirs()
                writeText(
                    """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1002 1062">""" +
                        """<metadata><c2pa:manifest>stub</c2pa:manifest></metadata>""" +
                        """<path fill="#0F2E3F" d="M0,0"/></svg>""",
                )
            }
            resolve("maquette/img").mkdirs()
            resolve("maquette/img/favicon.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg"><path fill="#0F2E3F" d="M0,0"/></svg>""",
            )
            resolve("jbake/assets/img").mkdirs()
            resolve("jbake/assets/img/favicon.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg"><path fill="#0F2E3F" d="M0,0"/></svg>""",
            )
            IDENTITY_GUARD_SOURCES.forEach { (name, _) ->
                resolve("src/main/kotlin/talaria/deploy/$name.kt").apply {
                    parentFile.mkdirs()
                    writeText("package talaria.deploy\n\nclass $name\n")
                }
            }
        }

    private fun brandBookDocument(): String =
        buildString {
            appendLine("= BRAND — Identité visuelle de talaria.school")
            appendLine()
            appendLine("== Palette")
            appendLine("--navy-dark #0f1b33 · --navy #16213e · marine #0F2E3F · crème #fcf9f0")
            appendLine("terracotta #c46f44 / #c36e43 · ambre #d97706")
            appendLine()
            appendLine("== Variantes")
            appendLine("nav, favicon, apple-touch, og:image, .brand-mark 50px")
            appendLine()
            appendLine("== Source de vérité")
            appendLine("jbake/assets/img/logo2/talaria_sandale_marine.svg")
            appendLine()
            appendLine("== Régénération")
            appendLine("tools/generate-favicon-sandal2.sh")
            appendLine()
            appendLine("== Gardes")
            appendLine("FaviconGuard · BrandScrollGuard · MaquetteParityGuard · JbakeDesignSystemGuard")
            appendLine()
            appendLine("== Invariants")
            appendLine("pastille 22 % · mark 90 % · maquette/ = source de dev, copie byte-identique")
        }

    private companion object {
        /** Guards the brand book must name, and the sources it must find present. */
        val IDENTITY_GUARD_SOURCES =
            listOf(
                "FaviconGuard" to "favicon",
                "BrandScrollGuard" to "brand",
                "MaquetteParityGuard" to "parity",
                "JbakeDesignSystemGuard" to "design system",
            )
    }
}
