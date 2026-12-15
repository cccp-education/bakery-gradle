package bakery.site.appearance

import bakery.i18n.repair.HeaderChromeMarkers
import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the appearance pipeline runs every declared pass on
 * a real site tree, reusing the shared mechanics, and is idempotent.
 */
class AppearanceApplierTest {
    @TempDir
    lateinit var site: File

    private val contactTemplate =
        """
        <section id="contact">
          <h2><!-- Contact --></h2>
          <form id="contact-form" action="/contact" method="post">
            <input name="name">
            <button type="submit">Send</button>
          </form>
          <div id="contact-alert" class="alert"></div>
        </section>
        """.trimIndent()

    private val menuTemplate =
        """
        <nav class="navbar">
          <div class="nav-item dropdown lang-switcher-container">
            <a href="#" class="nav-link">FR</a>
          </div>
        </nav>
        """.trimIndent()

    private val footerTemplate =
        """
        <footer>
          <script th:src="@{${'$'}{content.rootpath} + 'js/contact.js'}"></script>
        </footer>
        """.trimIndent()

    private val blogTemplate =
        """
        <div class="blog">
          <form class="search" role="search">
            <input type="search" name="q">
            <button type="submit">Search</button>
          </form>
          <div id="searchModal" class="modal"></div>
        </div>
        """.trimIndent()

    private val postTemplate =
        """
        <article>
          <div class="content">
            <p>Hello</p>
          </div>
        </article>
        """.trimIndent()

    private val referenceHeader =
        """
        <head>
          <title>Cheroliv</title>
        </head>
        """.trimIndent()

    private val variantHeader =
        """
        <head>
          <title>Cheroliv</title>
          <script type="application/ld+json">{"name":"Cheroliv","inLanguage": "fr"}</script>
        </head>
        """.trimIndent()

    private fun write(
        relative: String,
        text: String,
    ) {
        site.resolve(relative).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun writeTemplates(
        dir: String,
        header: String,
    ) {
        write("$dir/contact.thyme", contactTemplate)
        write("$dir/menu.thyme", menuTemplate)
        write("$dir/footer.thyme", footerTemplate)
        write("$dir/blog.thyme", blogTemplate)
        write("$dir/post.thyme", postTemplate)
        write("$dir/header.thyme", header)
    }

    private fun createSite() {
        writeTemplates("jbake/templates", referenceHeader)
        writeTemplates("jbake/i18n/en/templates", variantHeader)

        write(
            "i18n/contact-legend-labels.tsv",
            "#title\nfr\t\"Contact\"\nen\t\"Contact us\"\n",
        )
        write(
            "i18n/language-menu-labels.tsv",
            "#nativeName\tflag\tswitcherLabel\n" +
                "fr\t\"Français\"\t\"FR\"\t\"Sélectionner la langue\"\n" +
                "en\t\"English\"\t\"EN\"\t\"Select language\"\n",
        )
        write(
            "i18n/home-chrome-labels.tsv",
            "#heroPitch\theroCardTitle\n" +
                "fr\t\"Développeur formateur\"\t\"Ingénierie pédagogique\"\n" +
                "en\t\"Developer trainer\"\t\"Instructional engineering\"\n",
        )
        write(
            "i18n/interface-labels.tsv",
            "#home\nfr\t\"Accueil\"\nen\t\"Home\"\n",
        )
    }

    private fun spec(): AppearanceSpec =
        AppearanceSpec(
            labelsRoot = "i18n",
            contactLegend = ContactLegendSpec(),
            pagefindScope =
                PagefindScopeSpec(
                    templates = listOf("post.thyme", "menu.thyme", "footer.thyme", "blog.thyme"),
                    rules =
                        listOf(
                            PagefindAnchorSpec("article", """<div\s+class="content"[^>]*>""", "data-pagefind-body"),
                            PagefindAnchorSpec("nav", """<nav\b[^>]*>""", "data-pagefind-ignore"),
                            PagefindAnchorSpec("footer", """<footer\b[^>]*>""", "data-pagefind-ignore"),
                            PagefindAnchorSpec("modal", """<div\b[^>]*id="searchModal"[^>]*>""", "data-pagefind-ignore"),
                        ),
                ),
            searchWiring =
                SearchWiringSpec(
                    templates = listOf("blog.thyme", "footer.thyme"),
                    footerTemplates = listOf("footer.thyme"),
                    resultsContainer = """<div id="pagefind-results"></div>""",
                ),
            hreflang = HreflangSpec(template = "templates/header.thyme"),
            langSwitch =
                LangSwitchSpec(
                    startMarker = "<!-- che-i18n:lang-switcher:start -->",
                    endMarker = "<!-- che-i18n:lang-switcher:end -->",
                ),
            headerChrome =
                HeaderChromeSpec(
                    templates = listOf("header.thyme"),
                    markers =
                        HeaderChromeMarkers(
                            brand = "Cheroliv",
                            frenchBrand = "Cheroliv - Développeur Formateur",
                            frenchJobTitle = "Développeur Formateur",
                            frenchDescription = "Développeur formateur spécialisé",
                            frenchHomeLabel = "Accueil",
                            frenchLanguageCode = "fr",
                            frenchHints = listOf("Ingénierie", "Pédagogique"),
                        ),
                ),
        )

    private fun applier(): AppearanceApplier =
        AppearanceApplier(
            layout = VariantLayout(site.resolve("jbake")),
            siteRoot = site,
            languages = listOf("fr", "en"),
            defaultLanguage = "fr",
            labelsRoot = site.resolve("i18n"),
        )

    private fun read(relative: String): String = site.resolve(relative).readText()

    @Test
    fun `every declared pass runs on the reference and the variants`() {
        createSite()

        val report = applier().apply(spec())

        assertThat(report.steps.map { it.step })
            .containsExactly(
                AppearanceStep.CONTACT_LEGEND,
                AppearanceStep.PAGEFIND_SCOPE,
                AppearanceStep.SEARCH_WIRING,
                AppearanceStep.HREFLANG,
                AppearanceStep.LANG_SWITCH,
                AppearanceStep.HEADER_CHROME,
            )

        assertThat(report.step(AppearanceStep.CONTACT_LEGEND)!!.changed)
            .containsExactlyInAnyOrder(
                "jbake/templates/contact.thyme",
                "jbake/i18n/en/templates/contact.thyme",
            )
        assertThat(read("jbake/templates/contact.thyme"))
            .contains("""<legend class="contact-form-legend">Contact</legend>""")
        assertThat(read("jbake/i18n/en/templates/contact.thyme"))
            .contains("""<legend class="contact-form-legend">Contact us</legend>""")

        assertThat(read("jbake/templates/post.thyme")).contains("data-pagefind-body")
        assertThat(read("jbake/templates/menu.thyme")).contains("data-pagefind-ignore")

        assertThat(read("jbake/templates/blog.thyme")).contains("id=\"pagefind-search-form\"")
        assertThat(read("jbake/i18n/en/templates/blog.thyme")).contains("'../'")
        assertThat(read("jbake/templates/footer.thyme")).contains("js/search-pagefind.js")

        assertThat(read("jbake/templates/header.thyme")).contains("<!-- che-i18n:hreflang:start -->")
        assertThat(read("jbake/templates/header.thyme")).contains("hreflang=\"en\"")

        assertThat(read("jbake/templates/menu.thyme")).contains("<!-- che-i18n:lang-switcher:start -->")
        assertThat(read("jbake/i18n/en/templates/menu.thyme")).contains("<!-- che-i18n:lang-switcher:start -->")

        assertThat(report.step(AppearanceStep.HEADER_CHROME)!!.changed)
            .containsExactly("jbake/i18n/en/templates/header.thyme")
        assertThat(read("jbake/i18n/en/templates/header.thyme")).contains("\"inLanguage\": \"en\"")
    }

    @Test
    fun `a second run over a converged tree is a byte-identical no-op`() {
        createSite()
        applier().apply(spec())
        val snapshot =
            site
                .walkTopDown()
                .filter { it.isFile }
                .associate { it.relativeTo(site).path to it.readText() }

        val second = applier().apply(spec())

        assertThat(second.isNoOp).describedAs("Ink Economy Law: the second pass rewrites nothing").isTrue()
        site
            .walkTopDown()
            .filter { it.isFile }
            .forEach {
                assertThat(it.readText())
                    .describedAs(it.path)
                    .isEqualTo(snapshot.getValue(it.relativeTo(site).path))
            }
    }

    @Test
    fun `a missing variant is skipped, never created`() {
        createSite()
        applier().apply(spec())

        // The `de` language has no variant tree: it must never be materialised.
        assertThat(site.resolve("jbake/i18n/de")).doesNotExist()
    }
}
