package bakery.pos.deploy

import bakery.pos.loadPosSpec
import bakery.pos.orders.PriceCatalog
import java.io.File

/**
 * T-DATA-ONLY — the talaria site data the bakery client-i18n audits consume.
 *
 * The mechanics live in `bakery.i18n.client`; the page list, the supported
 * languages and the template → keys contract are this site's data, kept here
 * (test source) so the BDD acceptance still exercises the real corpus.
 */
object PosSiteData {
    /** The POS site root supplied by `-PsiteProjectDir` (posTest only). */
    fun siteDir(): File = File(System.getProperty("site.projectDir", ".")).absoluteFile

    /** The shop catalogue of the real site data (`site.model.yml` `pos.commerce`). */
    fun posSpec(): bakery.pos.PosSpec = loadPosSpec(siteDir())

    fun catalog(): PriceCatalog = PriceCatalog(posSpec().commerce)

    val PAGES =
        listOf(
            "index.html",
            "catalogue.html",
            "details.html",
            "panier.html",
            "suivi.html",
            "confirmation.html",
            "support.html",
            "contact.html",
            "blog.html",
            "archive.html",
        )

    /** Pages and assets the bake must produce (former `DeploymentContract` data). */
    val MANIFEST_PAGES =
        listOf(
            "index.html",
            "catalogue.html",
            "details.html",
            "panier.html",
            "suivi.html",
            "confirmation.html",
            "about.html",
            "contact.html",
            "support.html",
        )

    val MANIFEST_ASSETS =
        listOf(
            "css/style.css",
            "js/header.js",
            "js/i18n.js",
            "js/contact.js",
            "js/turnstile.js",
            "js/turnstile-config.local.js",
            "js/firebase-order-store.js",
            "js/firebase-payment-gateway.js",
        )

    /** The talaria accessibility baseline (former `AccessibilityGuard` rule set). */
    val A11Y_RULES = setOf("single-h1", "skip-link", "img-alt", "form-control-label")

    /** Pages audited for the accessibility baseline (former `AccessibilityGuard`). */
    val A11Y_PAGES =
        listOf(
            "index.html",
            "about.html",
            "catalogue.html",
            "details.html",
            "panier.html",
            "suivi.html",
            "confirmation.html",
            "contact.html",
            "support.html",
            "blog.html",
            "archive.html",
        )

    /** Pages whose internal navigation links are audited (former `LinkIntegrityGuard`). */
    val LINK_PAGES =
        listOf(
            "index.html",
            "catalogue.html",
            "details.html",
            "panier.html",
            "suivi.html",
            "confirmation.html",
            "support.html",
        )

    const val TEMPLATE_EXTENSION = ".thyme"

    val REFERENCE_LANGUAGES = listOf("fr", "en")

    val SUPPORTED_LANGUAGES =
        listOf(
            "fr",
            "en",
            "zh",
            "hi",
            "es",
            "ar",
            "bn",
            "pt",
            "ru",
            "ur",
            "it",
            "nl",
            "de",
            "el",
            "tr",
            "vi",
            "th",
            "id",
            "ko",
            "ja",
            "sr",
            "fa",
        )

    const val REFERENCE_LANGUAGE = "fr"

    val CATALOG_MARKER = Regex("""TALARIA\.I18N\.CATALOG\s*=\s*\{""")

    val CATALOG_LIST_FIELDS = listOf("objectives", "modules")

    val CATALOG_MODULE_FIELDS = listOf("title", "desc")

    val TEMPLATE_CONTRACTS: Map<String, List<String>> =
        linkedMapOf(
            "archive.thyme" to listOf("archive.title"),
            "blog.thyme" to listOf("blog.archiveLabel", "blog.archiveLink", "blog.recentTitle"),
            "details.thyme" to
                listOf(
                    "formation.bloc",
                    "formation.countModules",
                    "formation.select",
                    "formation.subtotal",
                    "formation.viewCart",
                ),
            "panier.thyme" to listOf("panier.fullName"),
            "tags.thyme" to listOf("blog.tagPrefix"),
        )
}
