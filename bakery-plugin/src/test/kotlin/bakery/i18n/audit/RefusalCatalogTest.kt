package bakery.i18n.audit

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

/**
 * S-078 — the refusal marker catalog.
 *
 * Each case is a **measured** sentence of the published corpus (the S-077 gate
 * knew five English phrases and flagged 124 articles; 268 carry a refusal). The
 * dynamic tests pin one family per language so a broken family names itself,
 * and the negative cases pin the false positives the differential rule must
 * never produce.
 */
class RefusalCatalogTest {
    @TestFactory
    fun `every measured refusal family is recognised`(): List<DynamicTest> =
        measured
            .map { (language, sentence) ->
                DynamicTest.dynamicTest("refusal family `$language`") {
                    assertThat(RefusalCatalog.containsRefusal(sentence))
                        .describedAs("$language must be a known refusal: $sentence")
                        .isTrue()
                }
            }

    @Test
    fun `the dominant english sentinel is recognised`() {
        val sentence = "Please provide the text you would like me to translate."

        assertThat(RefusalCatalog.containsRefusal(sentence)).isTrue()
    }

    @Test
    fun `the localized locale variant of the english sentinel is recognised`() {
        val sentence = "Please provide the French text you'd like me to translate into Thai."

        assertThat(RefusalCatalog.containsRefusal(sentence)).isTrue()
    }

    @Test
    fun `an empty payload of the model is recognised`() {
        assertThat(RefusalCatalog.containsRefusal("No source text provided, so nothing to translate."))
            .isTrue()
    }

    @Test
    fun `an authored prose about translation is never a refusal`() {
        val sentence = "Ce chapitre explique comment traduire un texte long sans perdre le sens."

        assertThat(RefusalCatalog.containsRefusal(sentence)).isFalse()
    }

    @Test
    fun `an authored french sentence naming the text to translate is never a refusal`() {
        val sentence = "Le texte à traduire est fourni par l'auteur au début de l'atelier."

        assertThat(RefusalCatalog.containsRefusal(sentence)).isFalse()
    }

    @Test
    fun `a bare politeness word is never a refusal`() {
        assertThat(RefusalCatalog.containsRefusal("Bitte beachten Sie, dass die meisten Distributionen das Paket anbieten."))
            .isFalse()
        assertThat(RefusalCatalog.containsRefusal("Παρακαλώ ελέγξτε τις οδηγίες πριν την εκτέλεση."))
            .isFalse()
    }

    @Test
    fun `the catalog declares the measured localised families`() {
        assertThat(RefusalCatalog.localizedLanguages())
            .contains("de", "el", "es", "pt", "vi", "tr", "th", "zh", "ru", "ko", "ar", "bn", "id", "fa", "sr")
    }

    private companion object {
        /** One verbatim refusal per measured family (corpus S-078). */
        val measured: List<Pair<String, String>> =
            listOf(
                "en" to "Please provide the text you would like me to translate.",
                "en-alt" to "Please send the French text you'd like translated into Thai.",
                "de" to "Bitte geben Sie den zu übersetzenden Text an",
                "el" to "Παρακαλώ παρέχετε το κείμενο που επιθυμείτε να μεταφράσω",
                "es" to "Por favor, proporcione el texto que desea traducir del francés.",
                "es-alt" to "No se proporcionó texto para traducir.",
                "es-alt2" to "No se ha proporcionado ningún texto para traducir.",
                "es-alt3" to "No hay texto para traducir.",
                "es-alt4" to "¿Cuál es el texto en francés que deseas traducir?",
                "pt" to "Por favor, forneça o texto em francês que deseja traduzir",
                "vi" to "Hãy cung cấp văn bản bạn muốn dịch",
                "tr" to "Lütfen çevirmek istediğiniz metni sağlayın",
                "th" to "โปรดระบุข้อความที่คุณต้องการให้แปลครับ",
                "zh" to "请提供需要翻译的文本。",
                "ru" to "Пожалуйста, предоставьте текст для перевода",
                "ko" to "번역할 텍스트를 제공해 주세요",
                "ar" to "يرجى تقديم النص الذي ترغب في ترجمته",
                "bn" to "অনুগ্রহ করে অনুবাদ করার জন্য পাঠ্যটি প্রদান করুন।",
                "id" to "Silakan berikan teks bahasa Prancis yang ingin Anda terjemahkan",
                "fa" to "لطفاً متنی که می‌خواهید ترجمه شود را وارد کنید",
                "sr" to "Molim vas, unesite tekst koji želite da prevedem",
            )
    }
}
