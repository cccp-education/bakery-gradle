package bakery.site.structure

import bakery.i18n.model.I18nMode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SiteStructureValidatorTest {
    private fun validModel(
        mode: SiteStructureMode = SiteStructureMode.PERSONAL_BRAND,
        subsite: SubSiteSpec? = null,
        identity: IdentitySpec = IdentitySpec("{{site.name}}", "{{site.host}}", "{{site.language}}"),
        i18n: I18nSpec = I18nSpec(I18nMode.BAKED, "en", listOf("en", "fr")),
        structure: StructureDirectories = StructureDirectories(),
        sections: List<SectionSpec> = defaultSections(),
        templates: TemplateSpec = TemplateSpec(listOf("index", "page", "header")),
        chrome: ChromeSpec = ChromeSpec(mapOf("header" to ChromeSlot(listOf("nav.blog")))),
        guards: GuardSpec = GuardSpec(artifactIntegrity = true, languageCoverage = true),
        schemaVersion: Int = SiteStructureModel.SCHEMA_VERSION,
    ): SiteStructureModel =
        SiteStructureModel(
            schemaVersion = schemaVersion,
            mode = mode,
            subsite = subsite,
            identity = identity,
            i18n = i18n,
            structure = structure,
            sections = sections,
            templates = templates,
            chrome = chrome,
            guards = guards,
        )

    private fun defaultSections(): List<SectionSpec> =
        listOf(
            SectionSpec("home", "", "page", "index", "index.adoc"),
            SectionSpec("blog", "blog", "index", "blog"),
        )

    private fun findings(model: SiteStructureModel): List<String> {
        val validation = SiteStructureValidator.validate(model)
        assertThat(validation).isInstanceOf(SiteStructureValidation.Invalid::class.java)
        return (validation as SiteStructureValidation.Invalid).findings
    }

    @Test
    fun `a complete model is valid`() {
        assertThat(SiteStructureValidator.validate(validModel())).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `rejects an unsupported schema version`() {
        assertThat(findings(validModel(schemaVersion = 2)))
            .anyMatch { it.startsWith("schema.version:") }
    }

    @Test
    fun `rejects blank identity fields and a malformed locale`() {
        val model = validModel(identity = IdentitySpec("", " ", "english"))

        assertThat(findings(model))
            .contains("identity.name: must not be blank")
            .contains("identity.host: must not be blank")
            .contains("identity.defaultLocale: expected a two-letter code or a {{placeholder}}")
    }

    @Test
    fun `accepts a placeholder locale`() {
        assertThat(SiteStructureValidator.validate(validModel())).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `rejects an i18n source outside the language list`() {
        val model = validModel(i18n = I18nSpec(I18nMode.BAKED, "de", listOf("en", "fr")))

        assertThat(findings(model)).contains("i18n.source: 'de' must belong to i18n.languages")
    }

    @Test
    fun `rejects duplicate and malformed languages`() {
        val model = validModel(i18n = I18nSpec(I18nMode.BAKED, "en", listOf("en", "en", "fr-FR")))

        assertThat(findings(model))
            .contains("i18n.languages: must not contain duplicates")
            .contains("i18n.languages: 'fr-FR' is not a two-letter code")
    }

    @Test
    fun `requires languages for a baked mode and forbids them for none`() {
        assertThat(findings(validModel(i18n = I18nSpec(I18nMode.BAKED, "en", emptyList()))))
            .contains("i18n.languages: must list the languages for i18n.mode=baked")
        assertThat(findings(validModel(i18n = I18nSpec(I18nMode.NONE, "en", listOf("en")))))
            .contains("i18n.languages: must be empty when i18n.mode=none")
    }

    @Test
    fun `rejects unsafe and duplicated directories`() {
        val structure = StructureDirectories(content = "/etc", assets = "/etc")
        val model = validModel(structure = structure, i18n = I18nSpec(I18nMode.AUTO, "en"))

        assertThat(findings(model))
            .contains("structure.content: '/etc' must be a relative path without '..'")
            .contains("structure.*: directories must be distinct")
    }

    @Test
    fun `rejects empty, duplicated and unsafe sections`() {
        val sections =
            listOf(
                SectionSpec("home", "", "page", "index", "index.adoc"),
                SectionSpec("home", "blog", "page", "page", "../escape.adoc"),
            )

        assertThat(findings(validModel(sections = sections, i18n = I18nSpec(I18nMode.AUTO, "en"))))
            .contains("sections: duplicate id 'home'")
            .contains("sections[home]: content '../escape.adoc' must be relative without '..'")
    }

    @Test
    fun `rejects duplicate section paths`() {
        val sections =
            listOf(
                SectionSpec("home", "", "page", "index", "index.adoc"),
                SectionSpec("about", "", "page", "page", "about.adoc"),
            )

        assertThat(findings(validModel(sections = sections, i18n = I18nSpec(I18nMode.AUTO, "en"))))
            .contains("sections: duplicate path ''")
    }

    @Test
    fun `rejects empty or duplicated templates`() {
        assertThat(findings(validModel(templates = TemplateSpec(emptyList()))))
            .contains("templates.required: must not be empty")
        assertThat(findings(validModel(templates = TemplateSpec(listOf("index", "index")))))
            .contains("templates.required: must not contain duplicates")
    }

    @Test
    fun `rejects duplicate chrome keys`() {
        val chrome = ChromeSpec(mapOf("header" to ChromeSlot(listOf("nav.blog", "nav.blog"))))

        assertThat(findings(validModel(chrome = chrome))).contains("chrome.slots[header]: keys must not contain duplicates")
    }

    @Test
    fun `rejects multilingual guards on a monolingual site`() {
        val model =
            validModel(
                i18n = I18nSpec(I18nMode.NONE, "en"),
                guards = GuardSpec(languageCoverage = true),
            )

        assertThat(findings(model))
            .contains("guards: language/reference/langSwitch guards require a multilingual i18n.mode")
    }

    @Test
    fun `accepts a software-lib sub-site`() {
        val model =
            validModel(
                mode = SiteStructureMode.SOFTWARE_LIB,
                subsite = SubSiteSpec("magic-stick", "magic-stick"),
                i18n = I18nSpec(I18nMode.NONE, "en"),
                guards = GuardSpec(),
            )

        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `accepts a client mode with declared dictionaries`() {
        val model =
            validModel(
                mode = SiteStructureMode.POS,
                i18n =
                    I18nSpec(
                        mode = I18nMode.CLIENT,
                        source = "en",
                        languages = listOf("en", "fr"),
                        dictionaries = listOf("maquette/js/i18n.js"),
                    ),
            )

        assertThat(SiteStructureValidator.validate(model)).isEqualTo(SiteStructureValidation.Valid)
    }

    @Test
    fun `rejects a client mode without dictionaries`() {
        val model = validModel(mode = SiteStructureMode.POS, i18n = I18nSpec(I18nMode.CLIENT, "en", listOf("en")))

        assertThat(findings(model))
            .contains("i18n.dictionaries: must list at least one dictionary for i18n.mode=client")
    }

    @Test
    fun `rejects unsafe, non-js and duplicated dictionaries`() {
        val model =
            validModel(
                mode = SiteStructureMode.POS,
                i18n =
                    I18nSpec(
                        mode = I18nMode.CLIENT,
                        source = "en",
                        languages = listOf("en"),
                        dictionaries = listOf("../i18n.js", "maquette/js/i18n.txt", "maquette/js/i18n.js", "maquette/js/i18n.js"),
                    ),
            )

        assertThat(findings(model))
            .contains("i18n.dictionaries: '../i18n.js' must be relative without '..'")
            .contains("i18n.dictionaries: 'maquette/js/i18n.txt' must be a .js file")
            .contains("i18n.dictionaries: must not contain duplicates")
    }

    @Test
    fun `rejects dictionaries on a baked mode`() {
        val model =
            validModel(
                i18n =
                    I18nSpec(
                        mode = I18nMode.BAKED,
                        source = "en",
                        languages = listOf("en"),
                        dictionaries = listOf("maquette/js/i18n.js"),
                    ),
            )

        assertThat(findings(model))
            .contains("i18n.dictionaries: only i18n.mode=client declares dictionaries")
    }

    @Test
    fun `rejects a sub-site on a non software-lib mode`() {
        val model = validModel(subsite = SubSiteSpec("magic-stick", "magic-stick"))

        assertThat(findings(model))
            .contains("subsite.parent: 'software-lib' must equal the model mode 'personal-brand'")
    }

    @Test
    fun `rejects a sub-site whose parent is not software-lib`() {
        val model =
            validModel(
                mode = SiteStructureMode.SOFTWARE_LIB,
                subsite = SubSiteSpec("magic-stick", "magic-stick", SiteStructureMode.PERSONAL_BRAND),
                i18n = I18nSpec(I18nMode.NONE, "en"),
                guards = GuardSpec(),
            )

        assertThat(findings(model))
            .contains("subsite.parent: only software-lib hosts sub-sites, was 'personal-brand'")
    }

    @Test
    fun `rejects a sub-site mount that is reserved or not a slug`() {
        val model =
            validModel(
                mode = SiteStructureMode.SOFTWARE_LIB,
                subsite = SubSiteSpec("magic-stick", "templates"),
                i18n = I18nSpec(I18nMode.NONE, "en"),
                guards = GuardSpec(),
            )
        val malformed =
            validModel(
                mode = SiteStructureMode.SOFTWARE_LIB,
                subsite = SubSiteSpec("magic", "Magic Stick"),
                i18n = I18nSpec(I18nMode.NONE, "en"),
                guards = GuardSpec(),
            )

        assertThat(findings(model))
            .contains("subsite.mount: 'templates' collides with a reserved directory")
        assertThat(findings(malformed))
            .contains("subsite.mount: 'Magic Stick' must be a kebab-case slug")
    }
}
