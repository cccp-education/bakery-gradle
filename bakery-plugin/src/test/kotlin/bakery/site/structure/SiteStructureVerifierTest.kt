package bakery.site.structure

import bakery.i18n.model.I18nMode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class SiteStructureVerifierTest {
    private fun resource(name: String): File = File(javaClass.getResource("/$name")!!.toURI())

    private fun modelOf(root: File): SiteStructureModel = SiteStructureYaml.parse(root.resolve("site.model.yml").readText())

    private fun findings(
        model: SiteStructureModel,
        root: File,
        forbiddenTerms: List<String> = emptyList(),
    ): List<String> {
        val verification = SiteStructureVerifier.verify(model, root, forbiddenTerms)
        assertThat(verification).isInstanceOf(SiteStructureVerification.Invalid::class.java)
        return (verification as SiteStructureVerification.Invalid).findings
    }

    @Test
    fun `the personal-brand resource is valid`() {
        val root = resource("site-personal-brand")

        assertThat(SiteStructureVerifier.verify(modelOf(root), root, listOf("cheroliv")))
            .isEqualTo(SiteStructureVerification.Valid)
    }

    @Test
    fun `the pos resource is valid with its client dictionary`() {
        val root = resource("site-pos")

        assertThat(SiteStructureVerifier.verify(modelOf(root), root, listOf("talaria")))
            .isEqualTo(SiteStructureVerification.Valid)
    }

    @Test
    fun `a declared template missing from the tree is rejected`() {
        val root = resource("site-personal-brand")
        val model = modelOf(root).copy(templates = modelOf(root).templates.copy(required = listOf("missing")))

        assertThat(findings(model, root))
            .anyMatch { it.contains("templates: 'missing'") }
    }

    @Test
    fun `a declared content file missing from the tree is rejected`() {
        val root = resource("site-personal-brand")
        val model =
            modelOf(root).copy(
                sections = modelOf(root).sections + SectionSpec("ghost", "ghost", "page", "page", "ghost.adoc"),
            )

        assertThat(findings(model, root))
            .anyMatch { it.contains("content 'ghost.adoc' does not exist") }
    }

    @Test
    fun `a baked mode missing a language variant is rejected`() {
        val root = resource("site-personal-brand")
        val model =
            modelOf(root).copy(
                i18n = I18nSpec(I18nMode.BAKED, "en", listOf("en", "fr", "zz")),
            )

        assertThat(findings(model, root))
            .anyMatch { it.contains("missing variant directory") && it.contains("zz") }
    }

    @Test
    fun `a baked source at the root does not need a variant directory`() {
        val root = Files.createTempDirectory("site-baked-source").toFile().resolve("site")
        resource("site-personal-brand").copyRecursively(root, overwrite = true)
        // The source (`en`) is the reference tree: it has no `i18n/en/` variant.
        root.resolve("i18n/en").deleteRecursively()

        assertThat(SiteStructureVerifier.verify(modelOf(root), root, emptyList()))
            .isEqualTo(SiteStructureVerification.Valid)
    }

    @Test
    fun `a client mode missing its dictionary is rejected`() {
        val root = resource("site-pos")
        val model =
            modelOf(root).copy(
                i18n =
                    I18nSpec(
                        I18nMode.CLIENT,
                        "en",
                        listOf("en", "fr"),
                        listOf("maquette/js/missing.js"),
                    ),
            )

        assertThat(findings(model, root))
            .anyMatch { it.contains("dictionary 'maquette/js/missing.js' does not exist") }
    }

    @Test
    fun `mode none contradicting a variant tree is rejected`() {
        val root = resource("site-personal-brand")
        val model = modelOf(root).copy(i18n = I18nSpec(I18nMode.NONE, "en"))

        assertThat(findings(model, root))
            .anyMatch { it.contains("mode=none contradicts the variant tree") }
    }

    @Test
    fun `a model without a home section is rejected`() {
        val root = resource("site-personal-brand")
        val model = modelOf(root).copy(sections = modelOf(root).sections.filterNot { it.path.isEmpty() })

        assertThat(findings(model, root)).contains("sections: no home section (path \"\")")
    }

    @Test
    fun `a sub-site mount colliding with a section is rejected`() {
        val root = resource("site-personal-brand")
        val model =
            modelOf(root).copy(
                mode = SiteStructureMode.SOFTWARE_LIB,
                subsite = SubSiteSpec("magic-stick", "blog"),
                i18n = I18nSpec(I18nMode.NONE, "en"),
            )

        assertThat(findings(model, root))
            .anyMatch { it.contains("subsite.mount: 'blog' collides with a section path") }
    }

    @Test
    fun `a forbidden term in the model is rejected`() {
        val root = resource("site-personal-brand")
        val model =
            modelOf(root).copy(
                sections = modelOf(root).sections + SectionSpec("secret", "cheroliv", "page", "page"),
            )

        assertThat(findings(model, root, listOf("cheroliv")))
            .anyMatch { it.contains("FORBIDDEN_TERM") }
    }

    @Test
    fun `an invalid model contract is rejected`() {
        val root = resource("site-personal-brand")
        val model = modelOf(root).copy(schemaVersion = 2)

        assertThat(findings(model, root)).anyMatch { it.startsWith("schema.version:") }
    }
}
