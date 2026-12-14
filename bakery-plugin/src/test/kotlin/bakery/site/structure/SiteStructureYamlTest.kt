package bakery.site.structure

import bakery.i18n.model.I18nMode
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class SiteStructureYamlTest {
    private val personalBrand =
        """
        schemaVersion: 1
        mode: personal-brand
        identity:
          name: "{{site.name}}"
          host: "{{site.host}}"
          defaultLocale: "{{site.language}}"
        i18n:
          mode: baked
          source: en
          languages: [en, fr]
        structure:
          bakeRoot: jbake
          content: content
          templates: templates
          assets: assets
          i18n: i18n
          maquette: maquette
        sections:
          - id: home
            path: ""
            type: page
            template: index
            content: index.adoc
          - id: blog
            path: blog
            type: index
            template: blog
        templates:
          required: [index, page, header]
          fragments: [hero_section]
        chrome:
          slots:
            header:
              keys: [nav.blog]
        guards:
          artifactIntegrity: true
          languageCoverage: true
        """.trimIndent()

    private val softwareLibSubsite =
        """
        schemaVersion: 1
        mode: software-lib
        subsite:
          id: magic-stick
          mount: magic-stick
          parent: software-lib
        identity:
          name: cccp.education
          host: https://cccp.education
          defaultLocale: en
        i18n:
          mode: none
        sections:
          - id: home
            path: ""
            type: page
            template: index
            content: index.adoc
        templates:
          required: [index, page]
        """.trimIndent()

    @Test
    fun `parses a personal-brand model with placeholders`() {
        val model = SiteStructureYaml.parse(personalBrand)

        assertThat(model.mode).isEqualTo(SiteStructureMode.PERSONAL_BRAND)
        assertThat(model.identity.name).isEqualTo("{{site.name}}")
        assertThat(model.i18n.mode).isEqualTo(I18nMode.BAKED)
        assertThat(model.i18n.languages).containsExactly("en", "fr")
        assertThat(model.sections.map { it.id }).containsExactly("home", "blog")
        assertThat(model.sections[1].content).isNull()
        assertThat(model.templates.required).containsExactly("index", "page", "header")
        assertThat(model.guards.languageCoverage).isTrue()
    }

    @Test
    fun `parses a sub-site overlay`() {
        val model = SiteStructureYaml.parse(softwareLibSubsite)

        assertThat(model.mode).isEqualTo(SiteStructureMode.SOFTWARE_LIB)
        assertThat(model.subsite).isEqualTo(SubSiteSpec("magic-stick", "magic-stick"))
        assertThat(model.i18n.mode).isEqualTo(I18nMode.NONE)
    }

    @Test
    fun `round-trips a model`() {
        val model = SiteStructureYaml.parse(personalBrand)

        val reparsed = SiteStructureYaml.parse(SiteStructureYaml.serialize(model))

        assertThat(reparsed).isEqualTo(model)
    }

    @Test
    fun `rejects an unknown property`() {
        val yaml = personalBrand.replace("mode: personal-brand", "mode: personal-brand\nunexpected: true")

        assertThatThrownBy { SiteStructureYaml.parse(yaml) }
            .hasMessageContaining("Unrecognized field \"unexpected\"")
    }

    @Test
    fun `rejects an unknown mode`() {
        val yaml = personalBrand.replace("mode: personal-brand", "mode: showcase")

        assertThatThrownBy { SiteStructureYaml.parse(yaml) }
            .hasRootCauseInstanceOf(IllegalArgumentException::class.java)
            .hasRootCauseMessage(
                "Unknown site structure mode 'showcase' " +
                    "(expected basic|blog|personal-brand|pos|software-lib)",
            )
    }

    @Test
    fun `parseOrNull degrades on blank or malformed input`() {
        assertThat(SiteStructureYaml.parseOrNull(null)).isNull()
        assertThat(SiteStructureYaml.parseOrNull("  ")).isNull()
        assertThat(SiteStructureYaml.parseOrNull("mode: [")).isNull()
    }
}
