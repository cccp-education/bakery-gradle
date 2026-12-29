package bakery.scaffold

/**
 * DSL bridge pour [ScaffoldIntention] — passage Gradle → domaine.
 *
 * Pattern identique a [bakery.article.ArticleIntentionDsl] :
 * - Open class avec var mutables pour le DSL Gradle
 * - Methode [toIntention()] pour convertir en modele domaine valide
 * - Validateurs dans le modele, pas dans la DSL
 */
public open class ScaffoldIntentionDsl {
    public var description: String = ""
    public var siteType: String = "blog"
    public var lang: String = "fr"
    public var projectName: String = ""

    /**
     * Convertit la DSL en modele domaine valide.
     *
     * @throws IllegalArgumentException si la description est vide
     * (la validation est deleguee au constructeur de [ScaffoldIntention])
     */
    public fun toIntention(): ScaffoldIntention =
        ScaffoldIntention(
            description = description,
            siteType = ScaffoldSiteType.fromStringOrDefault(siteType),
            lang = lang,
            projectName = projectName,
        )
}
