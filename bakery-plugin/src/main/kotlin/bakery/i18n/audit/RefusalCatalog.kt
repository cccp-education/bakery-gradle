package bakery.i18n.audit

/**
 * S-078 (i18n_review S-263 / P0.3) — the **refusal marker catalog**: the phrases
 * an LLM writes *instead of* a translation.
 *
 * The S-077 gate knew five English fragments transcribed by hand from the review
 * (`no (source )?text was provided to translate`, `please (send|provide) the
 * (french|source) text`, `intentionally garbled`, `nothing to translate`). The
 * measurement of the published corpus proves that set is a **strict subset**:
 *
 *   - the dominant model answer is `Please provide the text you would like me to
 *     translate.` (146 verbatim occurrences), plus its locale variants
 *     (`…the French text you'd like me to translate into Thai.`);
 *   - 15 languages ship a *localised* refusal (`Παρακαλώ δώστε μου το κείμενο…`,
 *     `Hãy cung cấp văn bản…`, `يرجى تقديم النص…`) that no English marker can see;
 *   - measured: **268 articles carry a refusal, the S-077 detector flagged 124**
 *     (the delta is documented in `artifact-integrity-baseline.txt`).
 *
 * Two properties make a wider catalog safe:
 *
 *   - **differential** — [ArtifactIntegrity] reports a refusal only when the
 *     French *reference* does not carry it too. An article about machine
 *     translation may legitimately quote a model refusal; a translation failure
 *     never appears in the source.
 *   - **measured** — every fragment below was read in the corpus, never guessed;
 *     it is a content phrase, never a bare politeness word (`Bitte`,
 *     `Παρακαλώ`, `請`), so ordinary prose stays out.
 *
 * Pure value object: no I/O, no Gradle, no network.
 */
public object RefusalCatalog {
    /** True when [text] carries any measured model refusal, English or localised. */
    public fun containsRefusal(text: String): Boolean = MARKERS.any { it.containsMatchIn(text) }

    /** The localised families the catalog knows — the audit surface, one per language. */
    public fun localizedLanguages(): Set<String> = LOCALIZED.keys

    /**
     * The English model sentinels. The shape is always *imperative request for
     * the source text* or *statement that no source text was supplied*, so the
     * fragment pairs a request with the word `text`, never a bare politeness
     * word (the article corpus is full of legitimate "please check…").
     */
    private val MODEL_SENTINELS: List<Regex> =
        listOf(
            Regex(
                """(?i)\bplease (send|provide)( me)? [^.\n]{0,60}\btext\b[^.\n]{0,60}(translate|translated|translation)""",
            ),
            Regex("""(?i)\b(send|provide)( me)? the [^.\n]{0,60}\btext\b[^.\n]{0,60}translated"""),
            Regex("""(?i)\bno (source |french |target )?text (was |is )?(provided|given|received|sent)"""),
            Regex("""(?i)\bno (source )?text (provided )?to translate\b"""),
            Regex("""(?i)\bnothing to translate\b"""),
            Regex("""(?i)\bintentionally (garbled|left blank|omitted)"""),
        )

    /**
     * The localised families, one measured verbatim fragment per language.
     * `de`, `el`, `es`, `pt`, `vi`, `tr`, `th`, `zh`, `ru`, `ko`, `ar`, `bn`,
     * `id`, `fa`, `sr` are the languages whose model answered in the target
     * language; the other six (`en`, `it`, `nl`, `hi`, `ja`, `ur`) answered in
     * English and are covered by [MODEL_SENTINELS].
     */
    private val LOCALIZED: Map<String, Regex> =
        mapOf(
            "de" to Regex("""(?i)(zu übersetzenden text|bitte (senden|stellen|geben) sie [^.\n]{0,40}text)"""),
            "el" to Regex("""([Ππ]αρακαλ[ώω] [^.\n]{0,50}κε[ίι]μενο)"""),
            "es" to
                Regex(
                    """(?i)(proporcione el texto|no se (?:ha )?proporcion(?:[oó]|ado|ada) (?:ning[uú]n )?texto|no hay texto para traducir|cu[aá]l es el texto[^?\n]{0,60}\btraducir\b)""",
                ),
            "pt" to Regex("""(?i)forne[çc]a o texto"""),
            "vi" to Regex("""(?i)h[ãa]y cung c[ấa]p v[ăa]n b[ảa]n"""),
            "tr" to Regex("""(?i)l[üu]tfen [^.\n]{0,40}metni"""),
            "th" to Regex("""(โปรดระบุข้อความ|กรุณาส่งข้อความ)"""),
            "zh" to Regex("""(请提供需要翻译的|請提供需要翻譯的)"""),
            "ru" to Regex("""([Пп]ожалуйста,? ([Пп]редоставьте|[Вв]ведите) текст)"""),
            "ko" to Regex("""(번역할 텍스트|번역할 텍스트를 제공)"""),
            "ar" to Regex("""(يرجى (تقديم النص|تزويدي بالنص))"""),
            "bn" to Regex("""(অনুবাদ করার জন্য পাঠ্য)"""),
            "id" to Regex("""(?i)silakan (berikan|masukkan) teks"""),
            "fa" to Regex("""(متنی که (می‌خواهید|باید) ترجمه شود)"""),
            "sr" to Regex("""(?i)molim vas,? (unesite )?tekst koji želite da prevedem"""),
        )

    private val MARKERS: List<Regex> = MODEL_SENTINELS + LOCALIZED.values
}
