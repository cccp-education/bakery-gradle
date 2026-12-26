package bakery.i18n

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * CHE-I18N-22 US-4 — prompt-leak guard on the bakery translation adapter.
 *
 * Observed on the real cccp.education run (nemotron-3-super:cloud): the model
 * occasionally echoed the *instruction block* as its answer (the "You are a
 * professional translator … Output only the translated text" preamble, followed
 * by the injected JBake reference). The adapter accepted it as a translation and
 * wrote a corrupted article — silent data loss.
 *
 * The guard treats a response containing the prompt preamble as a [TranslationResult.Failure]
 * so the caller keeps the source (the deltas are not marked translated).
 */
class LlmServiceTranslationAdapterLeakGuardTest {
    @Test
    fun `a response echoing the prompt preamble is rejected`() {
        val leaked =
            "You are a professional translator. JBake reference (this content uses JBake templates and conventions):\n" +
                "```html\n<div th:replace=\"~{menu :: menu}\"></div>\n```\n" +
                "Translate from fr to en.\nOutput only the translated text."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest("Bonjour", "fr", "en"))

        assertTrue(result is TranslationResult.Failure, "Prompt leak must be rejected, got: $result")
    }

    @Test
    fun `a response echoing only the role line is rejected`() {
        val adapter = LlmServiceTranslationAdapter(StubLlmService("You are a professional translator."))

        val result = adapter.translate(TranslationRequest("Bonjour", "fr", "en"))

        assertTrue(result is TranslationResult.Failure, "Prompt leak must be rejected, got: $result")
    }

    @Test
    fun `a legitimate translation is accepted`() {
        val adapter = LlmServiceTranslationAdapter(StubLlmService("Hello, world"))

        val result = adapter.translate(TranslationRequest("Bonjour le monde", "fr", "en"))

        assertTrue(result is TranslationResult.Success)
    }

    @Test
    fun `a translation that merely contains the word translator is accepted`() {
        val adapter = LlmServiceTranslationAdapter(StubLlmService("The translator is a professional."))

        val result = adapter.translate(TranslationRequest("Le traducteur est un professionnel.", "fr", "en"))

        assertTrue(result is TranslationResult.Success, "A genuine sentence must not be flagged: $result")
    }

    @Test
    fun `a response echoing the injected JBake reference is rejected`() {
        val leaked =
            "= ### Thymeleaf Template Examples\n" +
                "=== index.thyme (Homepage)\n```html\n<div th:replace=\"~{menu :: menu}\"></div>\n```"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest("Bonjour", "fr", "en"))

        assertTrue(result is TranslationResult.Failure, "Injected context leak must be rejected, got: $result")
    }

    @Test
    fun `a translated echo of the reference (other language) is rejected by structure`() {
        // German run: the model translated the injected reference and echoed its
        // Thymeleaf markup. No English marker remains — the structure must catch it.
        val leaked =
            "= ### Thymeleaf-Vorlagenbeispiele\n" +
                "=== index.thyme (Startseite)\n```html\n<div th:replace=\"~{menu :: menu}\"></div>\n```"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest("Bonjour", "fr", "de"))

        assertTrue(result is TranslationResult.Failure, "Structural leak must be rejected, got: $result")
    }

    @Test
    fun `a response inflating the source by an order of magnitude is rejected`() {
        val leaked = "x".repeat(4000)

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest("Bonjour", "fr", "de"))

        assertTrue(result is TranslationResult.Failure, "An inflated response must be rejected, got: $result")
    }

    @Test
    fun `a long but legitimate translation is accepted`() {
        val source = "Bonjour le monde"
        val translation = "Hallo Welt, dies ist eine deutlich laengere Uebersetzung mit vielen Woertern."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(translation))

        val result = adapter.translate(TranslationRequest(source, "fr", "de"))

        assertTrue(result is TranslationResult.Success, "A genuine verbose translation must pass: $result")
    }

    @Test
    fun `a structural marker absent from the source is rejected even when short`() {
        // Measured on the real run: 115 bytes of source, 406 bytes echoed with
        // translated reference headings (`### Thymeleaf Vorlagenbeispiele`).
        val source = "= Article 3\n:jbake-type: post\n\nContenu de article 3.\n"
        val leaked =
            "= ### Thymeleaf Vorlagenbeispiele\n=== index.thyme (Startseite)\n\n" +
                "=== post.thyme (Einzelner Beitrag)\n\nArtikel 3\n:jbake-type: post\n"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "de"))

        assertTrue(result is TranslationResult.Failure, "Structural leak must be rejected, got: $result")
    }

    @Test
    fun `a source that legitimately mentions a thyme file is not flagged`() {
        val source = "Voir le fichier post.thyme pour le template."
        val translation = "See the post.thyme file for the template."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(translation))

        val result = adapter.translate(TranslationRequest(source, "fr", "en"))

        assertTrue(result is TranslationResult.Success, "A genuine mention must pass: $result")
    }

    @Test
    fun `a translation embedding a reference fragment is rejected`() {
        // CHE-I18N-QUALITY D2 — measured on the real cccp.education corpus: the
        // model accepted a fragment translation then pasted a reference section
        // in the middle of a paragraph. The guard only tested response-level
        // leaks, so the hybrid was written and frozen by block checksums.
        val source = "._Public cible :_\nDéveloppeurs Kotlin de niveau intermédiaire à avancé."
        val leaked =
            "._Zielgruppe :_ ### Gradle Integration JBake can be integrated into Gradle builds " +
                "using the JBake Gradle plugin or by calling the JBake CLI directly:"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "de"))

        assertTrue(result is TranslationResult.Failure, "An embedded reference leak must be rejected, got: $result")
    }

    @Test
    fun `a translation embedding an LLM sentinel is rejected`() {
        // Measured: the model answered `(No output)` in place of a fragment and
        // the sentinel was written verbatim into 36 German articles.
        val source = "(https://fr.wikipedia.org/wiki/Interface_en_ligne_de_commande[CLI]) postgresql,"
        val leaked = "(No output)https://fr.wikipedia.org/wiki/Interface_en_ligne_de_commande[postgresql,"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "de"))

        assertTrue(result is TranslationResult.Failure, "An LLM sentinel must be rejected, got: $result")
    }

    @Test
    fun `a genuine translation containing a url is not flagged`() {
        val source = "Voir https://example.org/page pour la documentation."
        val translation = "See https://example.org/page for the documentation."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(translation))

        val result = adapter.translate(TranslationRequest(source, "fr", "en"))

        assertTrue(result is TranslationResult.Success, "A genuine sentence must not be flagged: $result")
    }

    @Test
    fun `a response carrying an English refusal sentinel is rejected`() {
        // Measured S-105: a diagram label was replaced by the model's refusal
        // instead of a translation (`CI_Failed --> Idle : Please provide…`).
        val source = "CI_Failed --> Idle : Échec CI"
        val leaked = "CI_Failed --> Idle : Please provide the French text you want translated into Thai."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "th"))

        assertTrue(result is TranslationResult.Failure, "A refusal sentinel must be rejected, got: $result")
    }

    @Test
    fun `a response carrying a parenthetical no-text sentinel is rejected`() {
        // Measured variants: `(No output, as there is no French text provided to
        // translate.)`, `(No visible content to translate.)`,
        // `(No text provided to translate.)`.
        val source = "Parse `graph.json` — supporte 3 formats : graphify natif (`nodes`, `links`)"
        val leaked = "Parse `graph.json` — supporta 3 formati : graphify nativo`nodes`(No output, as there is no French text provided to translate)`links`)"

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "it"))

        assertTrue(result is TranslationResult.Failure, "A no-text sentinel must be rejected, got: $result")
    }

    @Test
    fun `a response carrying a localised refusal is rejected`() {
        // Measured: `Nessun testo da tradurre è stato fornito.` (it) and
        // `ไม่มีข้อความต้นฉบับให้แปล` (th) — no English marker to catch them.
        val source = "Tableau récapitulatif des corrections"
        val italian = "Nessun testo da tradurre è stato fornito."
        val thai = "ไม่มีข้อความต้นฉบับให้แปล"

        val italianResult =
            LlmServiceTranslationAdapter(StubLlmService(italian))
                .translate(TranslationRequest(source, "fr", "it"))
        val thaiResult =
            LlmServiceTranslationAdapter(StubLlmService(thai))
                .translate(TranslationRequest(source, "fr", "th"))

        assertTrue(italianResult is TranslationResult.Failure, "Italian refusal must be rejected, got: $italianResult")
        assertTrue(thaiResult is TranslationResult.Failure, "Thai refusal must be rejected, got: $thaiResult")
    }

    @Test
    fun `a response leaking chain-of-thought is rejected`() {
        // Measured on it/0109: the model returned its own correction monologue
        // before the answer ("Oops I added extra char… Return exactly that.").
        val source = "La stratégie devient double :"
        val leaked =
            "La strategia diventa dopp :  Oops I added extra char. Need exactly one space before colon. " +
                "So \"La strategia diventa doppia :\" Yes there is a space before colon. " +
                "Check: \"La strategia diventa doppia :\" -> letters. Return exactly that."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(leaked))

        val result = adapter.translate(TranslationRequest(source, "fr", "it"))

        assertTrue(result is TranslationResult.Failure, "Chain-of-thought leak must be rejected, got: $result")
    }

    @Test
    fun `a source that legitimately quotes a refusal is not flagged`() {
        val source = "L'article cite « Please provide the text you would like me to translate. » comme exemple."
        val translation = "The article quotes \"Please provide the text you would like me to translate.\" as an example."

        val adapter = LlmServiceTranslationAdapter(StubLlmService(translation))

        val result = adapter.translate(TranslationRequest(source, "fr", "en"))

        assertTrue(result is TranslationResult.Success, "A quoted refusal in the source must pass: $result")
    }

    @Test
    fun `localized spanish refusal variants are rejected`() {
        // Measured on the es retranslation (S-146): the model inserted
        // "No se proporcionó texto para traducir." in otherwise translated text.
        val source = "La promesse du supercalculateur se heurte à une réalité comptable."
        val variants =
            listOf(
                "No se proporcionó texto para traducir. La promesa choca con una realidad contable.",
                "No se ha proporcionado ningún texto para traducir. La promesa choca con una realidad contable.",
                "No hay texto para traducir. La promesa choca con una realidad contable.",
                "¿Cuál es el texto en francés que deseas traducir? La promesa choca con una realidad contable.",
            )

        variants.forEach { response ->
            val adapter = LlmServiceTranslationAdapter(StubLlmService(response))
            val result = adapter.translate(TranslationRequest(source, "fr", "es"))
            assertTrue(result is TranslationResult.Failure, "Spanish refusal must be rejected, got: $result for: $response")
        }
    }

    private class StubLlmService(
        private val response: String,
    ) : bakery.llm.LlmService {
        override suspend fun complete(prompt: String): String = response
    }
}
