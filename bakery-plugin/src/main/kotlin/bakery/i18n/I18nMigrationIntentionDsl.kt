package bakery.i18n

public open class I18nMigrationIntentionDsl {
    public var siteDir: String = ""
    public var languages: List<String> = listOf("en")
    public var defaultLanguage: String = "fr"
    public var dryRun: Boolean = true

    public fun toIntention(): I18nMigrationIntention =
        I18nMigrationIntention(
            siteDir = siteDir,
            languages = languages,
            defaultLanguage = defaultLanguage,
            dryRun = dryRun,
        )
}
