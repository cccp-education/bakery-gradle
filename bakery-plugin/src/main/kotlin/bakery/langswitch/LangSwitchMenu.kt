package bakery.langswitch

public class LangSwitchMenu(
    public val supportedLanguages: List<String>,
    public val defaultLanguage: String,
    public val currentLanguage: String,
    public val currentPath: String,
) {
    init {
        require(supportedLanguages.isNotEmpty()) { "supportedLanguages must not be empty" }
        require(defaultLanguage in supportedLanguages) {
            "defaultLanguage '$defaultLanguage' is not in supportedLanguages: $supportedLanguages"
        }
        require(currentLanguage in supportedLanguages) {
            "currentLanguage '$currentLanguage' is not in supportedLanguages: $supportedLanguages"
        }
    }

    public fun generateLinks(): List<LangSwitchUrl> =
        supportedLanguages.map { lang ->
            LangSwitchUrl(
                targetLanguage = lang,
                currentLanguage = currentLanguage,
                currentPath = currentPath,
                defaultLanguage = defaultLanguage,
            )
        }
}
