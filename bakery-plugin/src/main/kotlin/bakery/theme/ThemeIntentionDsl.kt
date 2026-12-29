package bakery.theme

/**
 * DSL bridge pour [ThemeIntention] — passage Gradle → domaine.
 *
 * Pattern identique a [bakery.scaffold.ScaffoldIntentionDsl] :
 * - Open class avec var mutables pour le DSL Gradle
 * - Methode [toIntention()] pour convertir en modele domaine valide
 * - Validateurs dans le modele, pas dans la DSL
 *
 * BKY-IA-2 — Theme IA parametrique.
 */
public open class ThemeIntentionDsl {
    public var description: String = ""
    public var variant: String = "minimal"
    public var primaryColor: String? = null
    public var secondaryColor: String? = null
    public var accentColor: String? = null
    public var backgroundColor: String? = null
    public var textColor: String? = null
    public var fontFamily: String? = null
    public var headingFont: String? = null
    public var logoUrl: String? = null
    public var faviconUrl: String? = null

    /**
     * Convertit la DSL en modele domaine valide.
     *
     * @throws IllegalArgumentException si la description est vide
     */
    public fun toIntention(): ThemeIntention =
        ThemeIntention(
            description = description,
            variant = ThemeVariant.fromStringOrDefault(variant),
            overrides =
                ThemeOverrides(
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    accentColor = accentColor,
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    fontFamily = fontFamily,
                    headingFont = headingFont,
                    logoUrl = logoUrl,
                    faviconUrl = faviconUrl,
                ),
        )
}
