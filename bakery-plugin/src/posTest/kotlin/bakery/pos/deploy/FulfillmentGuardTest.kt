package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FulfillmentGuardTest {
    @Test
    @Tag("site")
    fun `the real talaria copy promises only what is delivered`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FulfillmentGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Fulfillment violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `a French promise of an SMS or a 24-hour link is refused`() {
        val project = baseProject()
        File(project, FulfillmentGuard.I18N_DICTIONARY)
            .writeText(dictionary("""      "faq.answer3": "vous receverez un lien SMS valable 24 heures","""))

        val result = FulfillmentGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind }).contains(FulfillmentGuard.FALSE_PROMISE)
        assertThat(result.violations.map { it.detail }.joinToString()).contains("SMS")
    }

    @Test
    fun `the same promise in another locale is tracked, not blocking`() {
        val project = baseProject()
        File(project, FulfillmentGuard.I18N_DICTIONARY)
            .writeText(
                dictionary(
                    """      "faq.answer3": "riceverai un link SMS valido 24 ore",""",
                    extraLocale =
                        """
                        it: {
                          "faq.answer3": "riceverai un link SMS valido 24 ore",
                        },
                        """.trimIndent(),
                ),
            )

        assertThat(FulfillmentGuard().verify(project).isSuccess).isTrue
    }

    @Test
    fun `a simulation label is refused in the reference copy`() {
        val project = baseProject()
        File(project, FulfillmentGuard.I18N_DICTIONARY)
            .writeText(dictionary("""      "panier.paySim": "(simulation)","""))

        val result = FulfillmentGuard().verify(project)

        assertThat(result.violations.map { it.detail }.joinToString()).contains("(simulation)")
    }

    @Test
    fun `a missing dictionary or template is reported`() {
        val project = baseProject()
        File(project, FulfillmentGuard.I18N_DICTIONARY).delete()

        val result = FulfillmentGuard().verify(project)

        assertThat(result.violations.map { it.kind }).contains(FulfillmentGuard.MISSING_FILE)
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-fulfillment-${System.nanoTime()}")
        File(dir, "maquette/js").mkdirs()
        File(dir, FulfillmentGuard.I18N_DICTIONARY).writeText(dictionary())
        File(dir, "maquette/js/header.js").writeText("Boutique en ligne sans compte · Paiement en ligne")
        listOf("maquette/panier.html", "maquette/confirmation.html", "maquette/index.html").forEach { path ->
            File(dir, path).writeText("<html><body>Payer</body></html>")
        }
        return dir
    }

    private fun dictionary(
        french: String = "",
        extraLocale: String = "",
    ): String =
        """
        var DICT = {
            fr: {
        $french
              "nav.home": "Accueil",
            },
            en: {
              "nav.home": "Home",
            },
        ${extraLocale.ifBlank { "" }}
        };
        """.trimIndent()
}
