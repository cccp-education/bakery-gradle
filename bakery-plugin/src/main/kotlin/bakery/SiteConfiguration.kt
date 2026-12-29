package bakery

import bakery.contact.ContactSecConfig
import bakery.dns.DnsConfig
import bakery.i18n.model.I18nSettings
import bakery.image.ImagesConfig
import bakery.netlify.NetlifyConfig
import bakery.seo.SeoConfig
import bakery.tree.SiteNodeDto
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import contracts.i18n.OllamaConfig

@JsonIgnoreProperties(ignoreUnknown = true)
public data class GitPushConfiguration(
    val from: String = "",
    val to: String = "",
    val repo: RepositoryConfiguration = RepositoryConfiguration(),
    val branch: String = "",
    val message: String = "",
)

public data class RepositoryConfiguration(
    val name: String = "",
    val repository: String = "",
    val credentials: RepositoryCredentials = RepositoryCredentials(),
) {
    public companion object {
        public const val ORIGIN: String = "origin"
        public const val CNAME: String = "CNAME"
        public const val REMOTE: String = "remote"
    }
}

public data class RepositoryCredentials(
    val username: String = "",
    val password: String = "",
) {
    override fun toString(): String =
        "RepositoryCredentials(username='${maskSecret(SecretField.Token(username))}', password='${maskSecret(SecretField.Password(password))}')"
}

@JsonIgnoreProperties(ignoreUnknown = true)
public data class SiteConfiguration(
    val bake: BakeConfiguration = BakeConfiguration(),
    val pushPage: GitPushConfiguration = GitPushConfiguration(),
    val pushMaquette: GitPushConfiguration = GitPushConfiguration(),
    /**
     * BKY-CI-MIRROR — publish the site source + mirror workflows to a CI runner
     * repo (e.g. cheroliv-contact/cheroliv.com). The repo is a derived mirror,
     * never a source of truth; `from`/`to` are build-relative scratch dirs.
     */
    val pushCiMirror: GitPushConfiguration = GitPushConfiguration(),
    val pushProfile: GitPushConfiguration? = null,
    val profileFiles: List<String> = emptyList(),
    val pushSource: GitPushConfiguration? = null,
    val pushTemplate: GitPushConfiguration? = null,
    val firebase: FirebaseContactFormConfig? = null,
    val googleForms: GoogleFormsConfig? = null,
    val firebaseAuth: FirebaseAuthConfig? = null,
    val comments: CommentsConfig? = null,
    val analytics: AnalyticsConfig? = null,
    val newsletter: NewsletterConfig? = null,
    val theme: ThemeConfig? = null,
    val layout: LayoutConfig? = null,
    val language: String = "fr",
    val supportedLanguages: List<String> = listOf("fr"),
    val tree: SiteNodeDto? = null,
    /** CHE-SITE-MODELS US-9b — i18n strategy (default: auto, layout-detected). */
    val i18n: I18nSettings = I18nSettings(),
    val ollama: OllamaConfig? = null,
    /** DNS provisioning — null means no provisioning at all (BKY-DNS). */
    val dns: DnsConfig? = null,
    /** Netlify deployment target — null means no Netlify task (BKY-NETLIFY). */
    val netlify: NetlifyConfig? = null,
    /** SEO injection — null means no SEO injection at all (BKY-SEO). */
    val seo: SeoConfig? = null,
    /** Contact form security scaffold — null means no scaffold (BKY-CONTACT-SEC). */
    val contact: ContactSecConfig? = null,
    /** AI article images — null means no image generation (BKY-ARTICLE-IMAGES). */
    val images: ImagesConfig? = null,
)

public data class BakeConfiguration(
    val srcPath: String = "",
    val destDirPath: String = "",
    val cname: String = "",
)

public data class FirebaseContactFormConfig(
    val project: FirebaseProjectInfo = FirebaseProjectInfo(),
    val firestore: FirebaseFirestoreSchema = FirebaseFirestoreSchema(),
    val callable: FirebaseCallableFunction = FirebaseCallableFunction(),
)

public data class FirebaseProjectInfo(
    val projectId: String = "",
    val apiKey: String = "",
)

public data class FirebaseFirestoreSchema(
    val contacts: FirebaseCollection = FirebaseCollection(),
    val messages: FirebaseCollection = FirebaseCollection(),
)

public data class FirebaseCollection(
    val name: String = "",
    val fields: List<FirebaseField> = emptyList(),
    val rulesEnabled: Boolean = false,
)

public data class FirebaseField(
    val name: String = "",
    val type: String = "",
)

public data class FirebaseCallableFunction(
    val name: String = "",
    val params: List<FirebaseCallableParam> = emptyList(),
)

public data class FirebaseCallableParam(
    val name: String = "",
    val type: String = "",
)

public data class GoogleFormsConfig(
    val formId: String = "",
    val width: String = "640",
    val height: String = "800",
    val allowMultiple: Boolean = false,
)

public data class FirebaseAuthConfig(
    val apiKey: String = "",
    val authDomain: String = "",
    val projectId: String = "",
)

public data class CommentsConfig(
    val enabled: Boolean = false,
    val collection: String = "comments",
)

public data class AnalyticsConfig(
    val provider: String = "",
    val domain: String = "",
    val scriptSrc: String = "",
)

public data class NewsletterConfig(
    val enabled: Boolean = false,
    val provider: String = "",
    val endpoint: String = "",
)

public data class ThemeConfig(
    val mode: String = "auto",
    val primaryColor: String = "#0d6efd",
    val secondaryColor: String = "#6c757d",
    val fontFamily: String = "",
    val logoUrl: String = "",
    val faviconUrl: String = "",
    /** Variante de catalogue — BKY-IA-2 */
    val variant: String = "",
    /** Couleur d'accent — BKY-IA-2 */
    val accentColor: String = "",
    /** Couleur de fond — BKY-IA-2 */
    val backgroundColor: String = "",
    /** Couleur de texte — BKY-IA-2 */
    val textColor: String = "",
    /** Police des titres — BKY-IA-2 */
    val headingFont: String = "",
)

public data class LayoutConfig(
    val layoutType: LayoutType = LayoutType.FULL_WIDTH,
)
