package bakery.site.appearance

import bakery.i18n.model.I18nMode
import bakery.i18n.repair.HeaderChromeMarkers
import bakery.site.structure.IdentitySpec
import bakery.site.structure.SectionSpec
import bakery.site.structure.SiteStructureMode
import bakery.site.structure.SiteStructureModel
import bakery.site.structure.StructureDirectories
import bakery.site.structure.TemplateSpec
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * SS-7-7 — the data acceptance of an appearance pipeline: every catalog carries
 * every language and non-blank slots; slot tables parse; pagefind anchors match a
 * template; the SEO host and header markers are not blank; the native toc-title
 * labels cover every language. The site owns the values, bakery owns the rule.
 */
class AppearanceDataAuditTest {
    @field:TempDir
    lateinit var site: File

    private fun write(
        path: String,
        text: String,
    ) = site.resolve(path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun model(
        contactCatalog: String = "contact-legend-labels.tsv",
        anchor: String = "<div[^>]*class=\"content\"></div>",
        tocTitleLabels: String = "",
    ) = SiteStructureModel(
        mode = SiteStructureMode.PERSONAL_BRAND,
        identity = IdentitySpec(name = "{{site.name}}", host = "{{site.host}}", defaultLocale = "fr"),
        i18n = bakery.site.structure.I18nSpec(mode = I18nMode.BAKED, source = "fr", languages = listOf("fr", "de")),
        structure = StructureDirectories(bakeRoot = "jbake", tocTitleLabels = tocTitleLabels),
        sections = listOf(SectionSpec(id = "home", path = "", type = "page", template = "index")),
        templates = TemplateSpec(required = listOf("index")),
        appearance =
            AppearanceSpec(
                labelsRoot = "labels",
                contactLegend = ContactLegendSpec(catalog = contactCatalog),
                pagefindScope =
                    PagefindScopeSpec(
                        templates = listOf("post.thyme"),
                        rules = listOf(PagefindAnchorSpec(name = "article", anchor = anchor, attribute = "data-pagefind-body")),
                    ),
                headerChrome =
                    HeaderChromeSpec(
                        templates = listOf("header.thyme"),
                        markers =
                            HeaderChromeMarkers(
                                brand = "Brand",
                                frenchBrand = "Brand FR",
                                frenchJobTitle = "Job",
                                frenchDescription = "Description",
                                frenchHomeLabel = "Accueil",
                                frenchLanguageCode = "fr",
                                frenchHints = listOf("hint"),
                            ),
                    ),
            ),
    )

    private fun validSite() {
        write("jbake/templates/post.thyme", "<div class=\"content\"></div>\n")
        write("labels/contact-legend-labels.tsv", "#title\nfr\t\"Contact\"\nde\t\"Kontakt\"\n")
        write("labels/home-chrome-labels.tsv", "#heroPitch\nfr\t\"Bonjour\"\nde\t\"Hallo\"\n")
        write("labels/interface-labels.tsv", "#home\nfr\t\"Accueil\"\nde\t\"Start\"\n")
        write("labels/language-menu-labels.tsv", "#nativeName\tflag\tswitcherLabel\nfr\t\"Français\"\t\"🇫🇷\"\t\"Langue\"\n")
    }

    @Test
    fun `a complete appearance pipeline passes`() {
        validSite()

        assertTrue(AppearanceDataAudit.audit(model(), site).isEmpty())
    }

    @Test
    fun `a catalog missing a language is reported`() {
        validSite()
        write("labels/contact-legend-labels.tsv", "#title\nfr\t\"Contact\"\n")

        assertTrue(
            AppearanceDataAudit.audit(model(), site).any { it.contains("missing language 'de'") },
        )
    }

    @Test
    fun `a blank label is reported`() {
        validSite()
        write("labels/contact-legend-labels.tsv", "#title\nfr\t\"\"\nde\t\"Kontakt\"\n")

        assertTrue(
            AppearanceDataAudit.audit(model(), site).any { it.contains("blank label 'title' for 'fr'") },
        )
    }

    @Test
    fun `a pagefind anchor that matches no template is reported`() {
        validSite()

        assertTrue(
            AppearanceDataAudit.audit(model(anchor = "<table[^>]*>"), site).any {
                it.contains("matches none of")
            },
        )
    }

    @Test
    fun `a missing slot table is reported`() {
        validSite()
        val appearance =
            model().appearance!!.copy(
                chromeSurfaces =
                    listOf(
                        ChromeSurfaceSpec(
                            name = "article",
                            templates = listOf("post.thyme"),
                            slots = "article-slots.tsv",
                            labels = "contact-legend-labels.tsv",
                        ),
                    ),
            )

        val findings = AppearanceDataAudit.audit(model().copy(appearance = appearance), site)

        assertTrue(findings.any { it.contains("missing 'article-slots.tsv'") })
    }

    @Test
    fun `the toc-title labels must cover every language`() {
        write("toc-title-labels.properties", "fr=Sommaire\n")

        val findings =
            AppearanceDataAudit.tocTitleLabelFindings(model(tocTitleLabels = "toc-title-labels.properties"), site)

        assertEquals(listOf("structure.tocTitleLabels: no non-blank title for 'de' in 'toc-title-labels.properties'"), findings)
    }

    @Test
    fun `complete toc-title labels pass`() {
        write("toc-title-labels.properties", "fr=Sommaire\nde=Inhalt\n")

        assertTrue(
            AppearanceDataAudit
                .tocTitleLabelFindings(
                    model(tocTitleLabels = "toc-title-labels.properties"),
                    site,
                ).isEmpty(),
        )
    }
}
