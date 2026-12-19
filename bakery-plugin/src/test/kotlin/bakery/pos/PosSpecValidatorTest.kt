package bakery.pos

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PosSpecValidatorTest {
    @Test
    fun `an empty POS spec is rejected with explicit missing paths`() {
        val violations = PosSpecValidator.validate(PosSpec())

        assertThat(violations.map { it.path }).contains(
            "pos.commerce.trainings",
            "pos.workflows.validate",
            "pos.brand.palette",
            "pos.favicon.sourceAssets",
            "pos.content.forbiddenPhrases",
            "pos.editorial.sections",
            "pos.design.fixedHeader.headerMount",
            "pos.design.brandScroll.brandLogoFile",
            "pos.design.responsive.requiredSelectors",
            "pos.design.jbake.pageMarkers",
            "pos.design.maquette.headerModule",
            "pos.firebase.secretPatterns",
            "pos.firestore.knownCollections",
            "pos.phone.version",
            "pos.contact.pages",
            "pos.maquette.mirroredPages",
        )
    }

    @Test
    fun `an unsupported schema version is a hard finding`() {
        val violations = PosSpecValidator.validate(PosSpec(schemaVersion = 99))

        assertThat(violations).anyMatch { it.code == "unsupported-schema" }
    }

    @Test
    fun `an invalid regex carries an actionable finding`() {
        val violation = PosSpecValidator.regexViolation("pos.test.pattern", "([")

        assertThat(violation).isNotNull
        assertThat(violation!!.code).isEqualTo("invalid-regex")
        assertThat(violation.path).isEqualTo("pos.test.pattern")
    }

    @Test
    fun `a blank regex is reported as missing`() {
        val violation = PosSpecValidator.regexViolation("pos.test.pattern", "  ")

        assertThat(violation!!.code).isEqualTo("missing")
    }

    @Test
    fun `loadPosSpec fails fast on an incomplete POS model`(
        @TempDir tmp: File,
    ) {
        File(tmp, "site.model.yml").writeText(
            """
            schemaVersion: 1
            mode: pos
            identity:
              name: Example
              host: https://example.test
              defaultLocale: fr
            i18n:
              mode: baked
              source: fr
              languages: [fr]
            structure:
              bakeRoot: jbake
              content: content
              templates: templates
              assets: assets
              i18n: i18n
              maquette: maquette
            templates:
              required: [index]
              fragments: []
            pos:
              schemaVersion: 1
              commerce:
                pricePerModule: 60
                modulesPerFormation: 7
                trainings: []
            """.trimIndent(),
        )

        assertThatThrownBy { loadPosSpec(tmp) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("pos.commerce.trainings")
    }
}
