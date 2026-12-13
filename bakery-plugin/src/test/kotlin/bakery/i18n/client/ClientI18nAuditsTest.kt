package bakery.i18n.client

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-MODELS US-9e — the client-side i18n audits: attribute census, per
 * language coverage floor, template wiring, and the nested catalogue shape.
 */
class ClientI18nAuditsTest {
    private val chrome =
        """
        var DICT = {
            fr: {
                "nav.home": "Accueil",
                "nav.blog": "Blog",
                "card.html": "<b>Accueil</b>"
            },
            en: {
                "nav.home": "Home",
                "nav.blog": "Blog"
            }
        };
        """.trimIndent()

    @Test
    fun `attribute keys are deduplicated in document order`() {
        val html = """<a data-i18n="a"></a><a data-i18n-ph="b"></a><a data-i18n="a"></a>"""

        assertThat(ClientDictionary.attributeKeys(html)).containsExactly("a", "b")
    }

    @Test
    fun `the floor excludes markup variants`() {
        val floor = ClientDictionary.floor(listOf(chrome), "fr")

        assertThat(floor).containsExactly("nav.blog", "nav.home")
    }

    @Test
    fun `an emitted key absent from every reference language is undefined`() {
        val pages = mapOf("index.html" to """<span data-i18n="nav.home"></span><span data-i18n="nav.ghost"></span>""")

        val violations = I18nKeyAudit.audit(pages, listOf(chrome), listOf("fr", "en"))

        assertThat(violations).containsExactly(UndefinedClientKey("index.html", "nav.ghost"))
    }

    @Test
    fun `a language missing a floor key is reported`() {
        val patch =
            """
            TALARIA.I18N.extend({
                de: {
                    "nav.home": "Startseite"
                }
            });
            """.trimIndent()

        val violations = I18nCoverageAudit.audit(listOf(chrome, patch), listOf("fr", "en", "de"), "fr")

        assertThat(violations).containsExactly(MissingClientTranslation("de", "nav.blog"))
    }

    @Test
    fun `a template key must be wired and defined`() {
        val templates =
            mapOf(
                "blog.thyme" to """<h1 data-i18n="nav.blog"></h1>""",
                "tags.thyme" to """<h1 data-i18n="nav.ghost"></h1>""",
                "archive.thyme" to """<h1>Archive</h1>""",
            )
        val contracts =
            mapOf(
                "blog.thyme" to listOf("nav.blog"),
                "tags.thyme" to listOf("nav.ghost"),
                "archive.thyme" to listOf("nav.home"),
            )

        val violations =
            TemplateI18nAudit.audit(templates, contracts, listOf(chrome), listOf("fr", "en"))

        assertThat(violations)
            .containsExactly(
                MissingTemplateKey("archive.thyme", "nav.home"),
                MissingTemplateKey("tags.thyme", "nav.ghost"),
            )
    }

    @Test
    fun `a catalogue language absent from the nested block is reported`() {
        val source =
            """
            TALARIA.I18N.CATALOG = {
                fr: {
                  fpa: {
                    title: "FPA",
                    objectives: [
                      "one",
                      "two"
                    ],
                    modules: [
                      { title: "a", desc: "b" }
                    ]
                  }
                },
                en: {
                  fpa: {
                    title: "FPA",
                    objectives: [
                      "one"
                    ],
                    modules: [
                      { title: "a" }
                    ]
                  }
                }
            };
            """.trimIndent()

        val violations =
            CatalogShapeAudit.audit(
                source = source,
                supportedLanguages = listOf("fr", "en", "de"),
                referenceLanguage = "fr",
                marker = Regex("""TALARIA\.I18N\.CATALOG\s*=\s*\{"""),
                listFields = listOf("objectives", "modules"),
                moduleFields = listOf("title", "desc"),
            )

        assertThat(violations)
            .contains(
                MissingCatalogEntry("en", "fpa.objectives(1/2)"),
                MissingCatalogEntry("en", "fpa.modules[].title/desc"),
                MissingCatalogEntry("de", CatalogShapeAudit.MISSING_LANGUAGE),
            )
    }

    @Test
    fun `a missing catalogue block is reported once`() {
        val violations =
            CatalogShapeAudit.audit(
                source = "var x = 1;",
                supportedLanguages = listOf("fr", "en"),
                referenceLanguage = "fr",
                marker = Regex("""TALARIA\.I18N\.CATALOG\s*=\s*\{"""),
                listFields = listOf("objectives"),
                moduleFields = listOf("title"),
            )

        assertThat(violations).containsExactly(MissingCatalogEntry("fr", CatalogShapeAudit.MISSING_CATALOGUE))
    }
}
