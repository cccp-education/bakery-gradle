package bakery.i18n

public open class ContentMigrationIntentionDsl {
    public var sourceDir: String = ""
    public var outputDir: String = ""
    public var sourceLanguage: String = "fr"
    public var targetLanguages: List<String> = listOf("en")
    public var dryRun: Boolean = true
    public var excludePaths: List<String> = emptyList()
    public var parallelism: Int = 1
    public var validation: String = "LENIENT"
    public var reopenDivergent: Boolean = false

    public fun toIntention(): ContentMigrationIntention =
        ContentMigrationIntention(
            sourceDir = sourceDir,
            outputDir = outputDir,
            sourceLanguage = sourceLanguage,
            targetLanguages = targetLanguages,
            dryRun = dryRun,
            excludePaths = excludePaths,
            parallelism = parallelism,
            validation = validation,
            reopenDivergent = reopenDivergent,
        )
}
