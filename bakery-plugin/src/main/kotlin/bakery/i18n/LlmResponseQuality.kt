package bakery.i18n

/**
 * CHE-I18N-REFUSAL-GUARD (S-105) — the measured refusal / chain-of-thought
 * sentinels an LLM writes *instead of* a translation.
 *
 * The prompt-leak guard already rejected a response echoing the instruction
 * block, but a model can answer a *fragment* with a polite refusal embedded in
 * otherwise translated text (or with its own correction monologue). Accepting
 * such a response writes English/meta prose into the published article — silent
 * data loss. Measured on the real cheroliv.com corpus during the S-105 rebuild
 * (`it`, `th`, `ur`): `(No output, as there is no French text provided to
 * translate)`, `Nessun testo da tradurre è stato fornito.`, `ไม่มีข้อความต้นฉบับให้แปล`,
 * `CI_Failed --> Idle : Please provide the French text…`, and a chain-of-thought
 * leak (`Oops I added extra char… Return exactly that.`).
 *
 * Every marker is **source-aware**: an article may legitimately quote a model
 * refusal (the site has such articles), so a fragment whose *source* already
 * carries the family is never flagged. The catalogue is the measured set from
 * the site's `RefusalCatalog` (English + 15 localised families) plus the
 * reasoning markers observed in S-105.
 *
 * Pure value object: no Gradle, no I/O, no network.
 */
internal object LlmResponseQuality {
    private val REFUSAL_MARKERS: List<Regex> =
        listOf(
            Regex(
                """(?i)\bplease (?:send|provide|supply|share|paste)(?: me)? [^.\n]{0,80}\btext\b[^.\n]{0,80}\b(?:translate|translated|translation)\b""",
            ),
            Regex(
                """(?i)\b(?:send|provide|supply)(?: me)? the [^.\n]{0,80}\btext\b[^.\n]{0,80}\btranslated\b""",
            ),
            Regex("""(?i)\bno (?:source |french |target )?text (?:was |is )?(?:provided|given|received|sent)\b"""),
            Regex("""(?i)\bno (?:source |french )?text (?:provided )?to translate\b"""),
            Regex("""(?i)\bno (?:visible |french |source )*(?:text|content) (?:to translate|provided|was provided)\b"""),
            Regex("""(?i)\b(?:i(?:'m| am)|we(?:'re| are)) unable to (?:perform |do )?the translation\b"""),
            Regex("""(?i)\bunable to perform the translation\b"""),
            Regex("""(?i)\bnothing to translate\b"""),
            Regex("""(?i)\bintentionally (?:garbled|left blank|omitted)\b"""),
            Regex("""(?i)\bhere is the translation\b"""),
            Regex("""(?i)\bas an ai language model\b"""),
            Regex("""(?i)\btext you (?:would like|want|wish) me to translate\b"""),
            // Localised families measured in the corpus (one per language).
            Regex("""(?i)(zu übersetzenden text|bitte (?:senden|stellen|geben) sie [^.\n]{0,40}text)"""),
            Regex("""([Ππ]αρακαλ[ώω] [^.\n]{0,50}κε[ίι]μενο)"""),
            Regex(
                """(?i)(proporcione el texto|no se (?:ha )?proporcion(?:[oó]|ado|ada) (?:ning[uú]n )?texto|no hay texto para traducir|cu[aá]l es el texto[^?\n]{0,60}\btraducir\b)""",
            ),
            Regex("""(?i)forne[çc]a o texto"""),
            Regex("""(?i)h[ãa]y cung c[ấa]p v[ăa]n b[ảa]n"""),
            Regex("""(?i)l[üu]tfen [^.\n]{0,40}metni"""),
            Regex("""(โปรดระบุข้อความ|กรุณาส่งข้อความ|ไม่มีข้อความ)"""),
            Regex("""(请提供需要翻译的|請提供需要翻譯的)"""),
            Regex("""([Пп]ожалуйста,? ([Пп]редоставьте|[Вв]ведите) текст)"""),
            Regex("""(번역할 텍스트|번역할 텍스트를 제공)"""),
            Regex("""(يرجى (تقديم النص|تزويدي بالنص))"""),
            Regex("""(অনুবাদ করার জন্য পাঠ্য)"""),
            Regex("""(?i)silakan (berikan|masukkan) teks"""),
            Regex("""(متنی که (می‌خواهید|باید) ترجمه شود)"""),
            Regex("""(?i)molim vas,? (unesite )?tekst koji želite da prevedem"""),
            Regex("""(?i)(nessun testo da tradurre|non è stato fornito alcun testo)"""),
        )

    /**
     * The model's own reasoning leaking into the answer. These are never part of
     * a translated fragment and are not language-specific.
     */
    private val REASONING_MARKERS: List<Regex> =
        listOf(
            Regex("""(?i)\boops[, ]+i added\b"""),
            Regex("""(?i)\breturn exactly that\b"""),
            Regex("""(?i)\bneed exactly one space\b"""),
            Regex("""(?i)</?think(?:ing)?>"""),
            Regex("""(?i)\blet me (?:check|make sure)\b"""),
        )

    private val MARKERS: List<Regex> = REFUSAL_MARKERS + REASONING_MARKERS

    /**
     * True when [text] carries a refusal / reasoning sentinel that [sourceText]
     * does not already quote. A refusal the source itself carries is legitimate
     * content and must not be rejected.
     */
    fun isRefusalOrMeta(
        text: String,
        sourceText: String,
    ): Boolean =
        MARKERS.any { marker ->
            marker.containsMatchIn(text) && !marker.containsMatchIn(sourceText)
        }
}
