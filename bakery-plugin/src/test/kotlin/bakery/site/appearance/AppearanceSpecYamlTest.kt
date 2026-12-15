package bakery.site.appearance

import bakery.site.structure.SiteStructureYaml
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the `appearance` section is an optional, strictly
 * validated part of `site.model.yml`.
 */
class AppearanceSpecYamlTest {
    private val base =
        """
        schemaVersion: 1
        mode: personal-brand
        identity:
          name: "{{site.name}}"
          host: "{{site.host}}"
          defaultLocale: fr
        templates:
          required: [index]
        """.trimIndent()

    @Test
    fun `a model without an appearance section has no appearance`() {
        val model = SiteStructureYaml.parse(base)

        assertThat(model.appearance).isNull()
    }

    @Test
    fun `an appearance section is parsed into the spec`() {
        val model =
            SiteStructureYaml.parse(
                base +
                    "\n" +
                    """
                    appearance:
                      labelsRoot: i18n
                      contactLegend:
                        template: contact.thyme
                        catalog: contact-legend-labels.tsv
                        slot: title
                      hreflang:
                        template: header.thyme
                        guardExpression: "${'$'}{content.uri != null}"
                      langSwitch:
                        catalog: language-menu-labels.tsv
                        startMarker: "<!-- s -->"
                        endMarker: "<!-- e -->"
                      headerChrome:
                        templates: [header.thyme]
                        markers:
                          brand: Cheroliv
                          frenchBrand: Cheroliv - Developpeur Formateur
                          frenchJobTitle: Developpeur Formateur
                          frenchDescription: Developpeur formateur specialise
                          frenchHomeLabel: Accueil
                          frenchLanguageCode: fr
                          frenchHints: [Ingenierie, Pedagogique]
                    """.trimIndent(),
            )

        val appearance = model.appearance!!
        val headerChrome = appearance.headerChrome!!
        assertThat(appearance.labelsRoot).isEqualTo("i18n")
        assertThat(appearance.contactLegend!!.slot).isEqualTo("title")
        assertThat(appearance.hreflang!!.guardExpression).isEqualTo("\${content.uri != null}")
        assertThat(appearance.langSwitch!!.startMarker).isEqualTo("<!-- s -->")
        assertThat(headerChrome.markers.brand).isEqualTo("Cheroliv")
        assertThat(headerChrome.markers.frenchHints).containsExactly("Ingenierie", "Pedagogique")
        // Undeclared passes stay null: they never run.
        assertThat(appearance.pagefindScope).isNull()
        assertThat(appearance.searchWiring).isNull()
    }

    @Test
    fun `an unknown appearance property is rejected loudly`() {
        val text =
            base +
                "\nappearance:\n  contactLegend:\n    template: contact.thyme\n    bogus: true\n"

        assertThat(runCatching { SiteStructureYaml.parse(text) }.isFailure).isTrue()
    }
}
