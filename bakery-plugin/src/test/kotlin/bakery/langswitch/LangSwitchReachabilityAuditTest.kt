package bakery.langswitch

import bakery.i18n.variant.VariantLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CHE-I18N-COVERAGE US-3 — the switcher reachability audit. */
class LangSwitchReachabilityAuditTest {
    private fun write(
        root: File,
        path: String,
        text: String,
    ) {
        root.resolve(path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun site(
        referenceMenu: String,
        deMenu: String = referenceMenu,
    ): File {
        val root = Files.createTempDirectory("bakery-langswitch-audit").toFile()
        write(root, "jbake/templates/menu.thyme", referenceMenu)
        write(root, "jbake/i18n/de/templates/menu.thyme", deMenu)
        return root
    }

    private fun audit(root: File) =
        LangSwitchReachabilityAudit.audit(
            layout = VariantLayout(root.resolve("jbake")),
            supported = listOf("fr", "de", "fa"),
            referenceLanguage = "fr",
            menuTemplate = "menu.thyme",
        )

    @Test
    fun `a menu offering exactly the reachable languages is clean`() {
        assertEquals(emptyList(), audit(site("""<a data-lang="fr">FR</a><a data-lang="de">DE</a>""")))
    }

    @Test
    fun `an offered language without a variant is a dead link`() {
        val violations = audit(site("""<a data-lang="de">DE</a><a data-lang="fa">FA</a>"""))

        assertTrue(violations.any { it.defect == LangSwitchReachabilityAudit.Defect.UNREACHABLE_LANGUAGE })
    }

    @Test
    fun `a reachable language missing from the menu is hidden`() {
        val violations = audit(site("""<a data-lang="fr">FR</a>"""))

        assertTrue(violations.any { it.defect == LangSwitchReachabilityAudit.Defect.MISSING_LANGUAGE })
    }

    @Test
    fun `a missing reference menu is reported`() {
        val root = site("""<a data-lang="de">DE</a>""")
        root.resolve("jbake/templates/menu.thyme").delete()

        val violations = audit(root)

        assertEquals(
            listOf(LangSwitchReachabilityAudit.Defect.MISSING_MENU),
            violations.map { it.defect },
        )
    }
}
