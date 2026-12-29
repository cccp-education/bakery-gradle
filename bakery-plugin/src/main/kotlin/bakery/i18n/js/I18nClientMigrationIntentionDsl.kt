package bakery.i18n.js

/**
 * EPIC BKY-I18N-JS — US BKY-I18N-JS-3 (propagate — US-4).
 *
 * DSL `bakery { i18nClient { ... } }` mirroring the intention. Defaults are
 * `dryRun = true` so an accidental invocation never calls the metered LLM
 * (Ink Economy Law) and `propagate = true` so the published site copy stays
 * byte-identical to the development source (decision S-039).
 */
public open class I18nClientMigrationIntentionDsl {
    public var sourceDirs: List<String> = emptyList()
    public var referenceLanguage: String = "fr"
    public var targetLanguages: List<String> = listOf("en")
    public var dryRun: Boolean = true
    public var propagate: Boolean = true

    public fun toIntention(): I18nClientMigrationIntention =
        I18nClientMigrationIntention(
            sourceDirs = sourceDirs,
            referenceLanguage = referenceLanguage,
            targetLanguages = targetLanguages,
            dryRun = dryRun,
            propagate = propagate,
        )
}
