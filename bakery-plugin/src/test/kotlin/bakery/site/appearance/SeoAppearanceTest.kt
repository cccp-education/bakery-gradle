package bakery.site.appearance

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the `seo` pass renders the canonical sitemap and the
 * robots submission list for the reference and every variant, from site data
 * (host + optional record filter), and is idempotent.
 */
class SeoAppearanceTest {
    @TempDir
    lateinit var site: File

    private val spec =
        AppearanceSpec(
            labelsRoot = "i18n",
            seo =
                SeoSpec(
                    sitemapTemplate = "templates/sitemap.thyme",
                    robotsPath = "content/robots.txt",
                    host = "https://example.com/",
                ),
        )

    private fun write(
        relative: String,
        text: String,
    ) {
        site.resolve(relative).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    private fun createSite() {
        write("jbake/templates/sitemap.thyme", "<placeholder/>\n")
        write("jbake/content/robots.txt", "\n")
        write("jbake/i18n/en/templates/sitemap.thyme", "<placeholder/>\n")
        write("jbake/i18n/en/content/robots.txt", "\n")
    }

    private fun applier(): AppearanceApplier =
        AppearanceApplier(
            layout = VariantLayout(site.resolve("jbake")),
            siteRoot = site,
            languages = listOf("fr", "en"),
            defaultLanguage = "fr",
            labelsRoot = site.resolve("i18n"),
        )

    @Test
    fun `the seo pass renders the sitemap and robots for the reference and the variants`() {
        createSite()

        val report = applier().apply(spec)

        val seo = report.step(AppearanceStep.SEO)
        assertThat(seo).isNotNull
        assertThat(seo!!.changed).contains(
            "jbake/templates/sitemap.thyme",
            "jbake/i18n/en/templates/sitemap.thyme",
            "jbake/content/robots.txt",
            "jbake/i18n/en/content/robots.txt",
        )

        val robots = site.resolve("jbake/content/robots.txt").readText()
        assertThat(robots).contains("User-agent: *")
        assertThat(robots).contains("Sitemap: https://example.com/sitemap.xml")
        assertThat(robots).contains("Sitemap: https://example.com/en/sitemap.xml")

        assertThat(site.resolve("jbake/templates/sitemap.thyme").readText())
            .describedAs("the placeholder is replaced by the rendered sitemap")
            .doesNotContain("<placeholder/>")
    }

    @Test
    fun `a second run over a converged tree is a byte-identical no-op`() {
        createSite()
        applier().apply(spec)

        val second = applier().apply(spec)

        assertThat(second.isNoOp).isTrue()
    }
}
