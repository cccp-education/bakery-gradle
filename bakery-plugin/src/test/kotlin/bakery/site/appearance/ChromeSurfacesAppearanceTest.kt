package bakery.site.appearance

import bakery.i18n.variant.VariantLayout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the `chromeSurfaces` pass drives the shared
 * `ChromeRewrite` over a declared surface (templates + slot table + label
 * catalog), localises the variants, leaves the reference byte-identical (its
 * label is already native) and is idempotent.
 */
class ChromeSurfacesAppearanceTest {
    @TempDir
    lateinit var site: File

    private val referenceMenu = """<a class="nav-link" href="#home">Accueil</a>"""

    private val spec =
        AppearanceSpec(
            labelsRoot = "i18n",
            chromeSurfaces =
                listOf(
                    ChromeSurfaceSpec(
                        name = "interface",
                        templates = listOf("menu.thyme"),
                        slots = "interface-slots.tsv",
                        labels = "interface-labels.tsv",
                        skipWhenTemplateMissing = true,
                    ),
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
        write("jbake/templates/menu.thyme", referenceMenu)
        write("jbake/i18n/en/templates/menu.thyme", referenceMenu)
        write(
            "i18n/interface-slots.tsv",
            "# name\tanchor\n" +
                "home\t<a class=\"nav-link\" href=\"#home\">([^<]+)</a>\n",
        )
        write("i18n/interface-labels.tsv", "#home\nfr\t\"Accueil\"\nen\t\"Home\"\n")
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
    fun `a chrome surface localises the variant and leaves the reference byte-identical`() {
        createSite()

        val report = applier().apply(spec)

        assertThat(report.step(AppearanceStep.CHROME_SURFACES)!!.changed)
            .containsExactly("jbake/i18n/en/templates/menu.thyme")
        assertThat(site.resolve("jbake/i18n/en/templates/menu.thyme").readText())
            .contains(">Home<")
        assertThat(site.resolve("jbake/templates/menu.thyme").readText())
            .describedAs("the reference label is already native — Ink Economy Law")
            .isEqualTo(referenceMenu)
    }

    @Test
    fun `a second run over a converged tree is a byte-identical no-op`() {
        createSite()
        applier().apply(spec)

        val second = applier().apply(spec)

        assertThat(second.isNoOp).isTrue()
        assertThat(site.resolve("jbake/i18n/en/templates/menu.thyme").readText())
            .contains(">Home<")
    }

    @Test
    fun `a missing variant directory is skipped, never created`() {
        createSite()
        applier().apply(spec)

        assertThat(site.resolve("jbake/i18n/de")).doesNotExist()
    }
}
