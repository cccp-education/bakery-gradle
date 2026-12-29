package bakery

import bakery.a11y.AccessibilityDsl
import bakery.article.ArticleIntentionDsl
import bakery.i18n.ContentMigrationIntentionDsl
import bakery.i18n.I18nMigrationIntentionDsl
import bakery.i18n.js.I18nClientMigrationIntentionDsl
import bakery.image.ImagesDsl
import bakery.lens.AugmentedContextDsl
import bakery.llm.IaConfig
import bakery.netlify.NetlifyDsl
import bakery.scaffold.ScaffoldIntentionDsl
import bakery.theme.ThemeIntentionDsl
import org.gradle.api.Action
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import javax.inject.Inject

/**
 * DSL extension for bakery configuration.
 *
 * Usage:
 * ```
 * bakery {
 *     configPath = "site.yml"
 *     sitesBaseDir = "..."
 *     siteName = "..."
 *     siteType = "blog"        // blog | basic
 *     ia {
 *         baseUrl = "http://localhost:11464"
 *         modelName = "gpt-oss:120b-cloud"
 *     }
 * }
 * ```
 */
public open class BakeryExtension
    @Inject
    constructor(
        objects: ObjectFactory,
    ) {
        public val configPath: Property<String> = objects.property(String::class.java)
        public val sitesBaseDir: Property<String> = objects.property(String::class.java)
        public val siteName: Property<String> = objects.property(String::class.java)

        /**
         * Type de site JBake à scaffolding.
         * - `"blog"` (défaut) : site/blog classique avec articles, tags, archives
         * - `"basic"` : site minimal (index, about, contact)
         */
        public val siteType: Property<String> = objects.property(String::class.java)

        /** Configuration du service IA (LangChain4j + Ollama) — BKY-IA-0 */
        public val ia: IaConfig = IaConfig()

        /** Configuration Google Forms embed — BKY-JB-3 */
        public val googleForms: GoogleFormsDsl = GoogleFormsDsl()

        /** Configuration Firebase Auth + Comments — BKY-JB-4 */
        public val firebaseAuth: FirebaseAuthDsl = FirebaseAuthDsl()

        /** Configuration Comments (Firestore) — BKY-JB-4 */
        public val commentsConfig: CommentsDsl = CommentsDsl()

        /** Configuration Analytics (Plausible/Matomo) — BKY-JB-5 */
        public val analytics: AnalyticsDsl = AnalyticsDsl()

        /** Configuration Newsletter (mail footer) — BKY-JB-5 */
        public val newsletter: NewsletterDsl = NewsletterDsl()

        /** Configuration Theme (CSS variables, dark/light, logo) — BKY-JB-6 */
        public val theme: ThemeDsl = ThemeDsl()

        /** Configuration Layout (FULL_WIDTH, SIDEBAR_LEFT, SIDEBAR_RIGHT, CENTERED) — BKY-JB-7 */
        public val layout: LayoutDsl = LayoutDsl()

        /** Configuration Article Intention (topic, ton, audience, keywords, lang) — BKY-JB-8 */
        public val articleIntention: ArticleIntentionDsl = ArticleIntentionDsl()

        /** Configuration Augmented Context (Pattern LENTILLE) — BKY-LENS */
        public val augmentedContext: AugmentedContextDsl = AugmentedContextDsl()

        /** Configuration Scaffold Intention (description, siteType, lang, projectName) — BKY-IA-1 */
        public val scaffoldIntention: ScaffoldIntentionDsl = ScaffoldIntentionDsl()

        /** Configuration Theme Intention (description, variante, surcharges) — BKY-IA-2 */
        public val themeIntention: ThemeIntentionDsl = ThemeIntentionDsl()

        /** Configuration I18n Migration Intention (siteDir, languages, defaultLanguage, dryRun) — BKY-I18N-MIG */
        public val i18nMigration: I18nMigrationIntentionDsl = I18nMigrationIntentionDsl()

        /** Configuration Content I18n Migration Intention (sourceDir, outputDir, targetLanguages, sourceLanguage, dryRun) — BKY-I18N-REAL */
        public val contentI18nMigration: ContentMigrationIntentionDsl = ContentMigrationIntentionDsl()

        /** Configuration I18n Client Intention (sourceDirs, referenceLanguage, targetLanguages, dryRun) — BKY-I18N-JS */
        public val i18nClient: I18nClientMigrationIntentionDsl = I18nClientMigrationIntentionDsl()

        /** Configuration Accessibilité (auditDir, reportPath, conformanceLevel) — BKY-A11Y-1 */
        public val a11y: AccessibilityDsl = AccessibilityDsl(objects)

        /** Configuration Netlify (siteId, tokenEnv, deploy, toml) — BKY-NETLIFY */
        public val netlify: NetlifyDsl = NetlifyDsl()

        /** Configuration AI article images (provider, scope, style) — BKY-ARTICLE-IMAGES */
        public val images: ImagesDsl = ImagesDsl()

        /** Langue active du site (code ISO 639-1, ex: "fr", "en", "ar") — BKY-I18N */
        public val language: Property<String> = objects.property(String::class.java)

        /** Langues supportées (liste de codes ISO 639-1) — BKY-I18N */
        public val supportedLanguages: ListProperty<String> = objects.listProperty(String::class.java)

        /** DSL : bakery { googleForms { ... } } */
        public fun googleForms(action: Action<GoogleFormsDsl>) {
            action.execute(googleForms)
        }

        /** DSL : bakery { firebaseAuth { ... } } */
        public fun firebaseAuth(action: Action<FirebaseAuthDsl>) {
            action.execute(firebaseAuth)
        }

        /** DSL : bakery { commentsConfig { ... } } */
        public fun commentsConfig(action: Action<CommentsDsl>) {
            action.execute(commentsConfig)
        }

        /** DSL : bakery { analytics { ... } } */
        public fun analytics(action: Action<AnalyticsDsl>) {
            action.execute(analytics)
        }

        /** DSL : bakery { newsletter { ... } } */
        public fun newsletter(action: Action<NewsletterDsl>) {
            action.execute(newsletter)
        }

        /** DSL : bakery { theme { ... } } */
        public fun theme(action: Action<ThemeDsl>) {
            action.execute(theme)
        }

        /** DSL : bakery { layout { ... } } */
        public fun layout(action: Action<LayoutDsl>) {
            action.execute(layout)
        }

        /** DSL : bakery { articleIntention { ... } } */
        public fun articleIntention(action: Action<ArticleIntentionDsl>) {
            action.execute(articleIntention)
        }

        /** DSL : bakery { ia { ... } } */
        public fun ia(action: Action<IaConfig>) {
            action.execute(ia)
        }

        /** DSL : bakery { augmentedContext { ... } } */
        public fun augmentedContext(action: Action<AugmentedContextDsl>) {
            action.execute(augmentedContext)
        }

        /** DSL : bakery { scaffoldIntention { ... } } — BKY-IA-1 */
        public fun scaffoldIntention(action: Action<ScaffoldIntentionDsl>) {
            action.execute(scaffoldIntention)
        }

        /** DSL : bakery { themeIntention { ... } } — BKY-IA-2 */
        public fun themeIntention(action: Action<ThemeIntentionDsl>) {
            action.execute(themeIntention)
        }

        /** DSL : bakery { i18nMigration { ... } } — BKY-I18N-MIG */
        public fun i18nMigration(action: Action<I18nMigrationIntentionDsl>) {
            action.execute(i18nMigration)
        }

        /** DSL : bakery { contentI18nMigration { ... } } — BKY-I18N-REAL */
        public fun contentI18nMigration(action: Action<ContentMigrationIntentionDsl>) {
            action.execute(contentI18nMigration)
        }

        /** DSL : bakery { i18nClient { ... } } — BKY-I18N-JS */
        public fun i18nClient(action: Action<I18nClientMigrationIntentionDsl>) {
            action.execute(i18nClient)
        }

        /** DSL : bakery { a11y { ... } } — BKY-A11Y-1 */
        public fun a11y(action: Action<AccessibilityDsl>) {
            action.execute(a11y)
        }

        /** DSL : bakery { netlify { ... } } — BKY-NETLIFY */
        public fun netlify(action: Action<NetlifyDsl>) {
            action.execute(netlify)
        }

        /** DSL : bakery { images { ... } } — BKY-ARTICLE-IMAGES */
        public fun images(action: Action<ImagesDsl>) {
            action.execute(images)
        }
    }
