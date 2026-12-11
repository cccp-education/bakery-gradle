package bakery.scenarios

/**
 * Fake-translation helper: `document` 0.0.43's non-Latin source-fallback guard
 * rejects a Latin fragment for a non-Latin target. The bakery fakes prepend the
 * `[lang]` marker (which the assertions rely on) to the French source, so without
 * a target-script character they look like a source fallback. Append one
 * character of the target script to make the fake a credible translation.
 */
object TargetScriptSample {
    private val samples =
        mapOf(
            "zh" to "中",
            "hi" to "ह",
            "ar" to "ع",
            "bn" to "অ",
            "ru" to "Р",
            "ur" to "ا",
            "fa" to "ف",
            "ja" to "日",
            "ko" to "한",
            "th" to "ก",
            "el" to "Ε",
        )

    fun suffix(language: String): String = samples[language]?.let { " $it" } ?: ""
}
