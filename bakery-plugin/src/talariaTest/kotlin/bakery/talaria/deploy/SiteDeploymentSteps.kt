package bakery.talaria.deploy

import bakery.a11y.scanStructural
import bakery.i18n.client.CatalogShapeAudit
import bakery.i18n.client.I18nCoverageAudit
import bakery.i18n.client.I18nKeyAudit
import bakery.i18n.client.TemplateI18nAudit
import bakery.langswitch.LangSwitchClientParity
import bakery.verify.BakedArtifactManifest
import bakery.verify.LinkIntegrityAudit
import bakery.verify.TemplateExtensionAudit
import io.cucumber.java8.En
import org.jbake.app.Oven
import java.io.File

class SiteDeploymentSteps : En {
    private lateinit var sourceDir: File
    private lateinit var outputDir: File
    private var ovenErrors: List<Throwable> = emptyList()

    init {
        Given("the talaria JBake source exists") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            sourceDir = projectDir.resolve("jbake")
            assert(sourceDir.exists()) { "JBake source dir not found: $sourceDir" }
        }

        When("I bake the site") {
            outputDir = File(System.getProperty("java.io.tmpdir"), "talaria-bdd-${System.nanoTime()}")
            outputDir.mkdirs()
            val oven = Oven(sourceDir, outputDir, false)
            oven.bake()
            ovenErrors = oven.errors
        }

        Then("the output contains the page {string}") { page: String ->
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            assert(File(outputDir, page).exists()) { "Missing page: $page in $outputDir" }
        }

        Then("the output contains the asset {string}") { asset: String ->
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            assert(File(outputDir, asset).exists()) { "Missing asset: $asset in $outputDir" }
        }

        Then("the baked {string} references {string}") { page: String, referenced: String ->
            val html = File(outputDir, page).readText()
            assert(html.contains(referenced)) { "Page $page does not reference $referenced" }
        }

        Then("the baked {string} does not contain {string}") { page: String, fragment: String ->
            val html = File(outputDir, page).readText()
            assert(!html.contains(fragment)) { "Page $page still contains legacy fragment $fragment" }
        }

        Then("the deployment contract is satisfied") {
            val missing =
                BakedArtifactManifest(
                    TalariaSiteData.MANIFEST_PAGES,
                    TalariaSiteData.MANIFEST_ASSETS,
                ).missing(outputDir)
            assert(missing.isEmpty()) { "Deployment contract violated: missing $missing" }
        }

        Then("no baked page has a dead internal link") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val dead = LinkIntegrityAudit.audit(outputDir, TalariaSiteData.LINK_PAGES)
            assert(dead.isEmpty()) { "Dead links found: $dead" }
        }

        Then("no baked page exposes a raw i18n key") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val dictionary = sourceDir.resolve("assets/js/i18n.js")
            assert(dictionary.exists()) { "i18n dictionary not found: $dictionary" }
            val baked =
                TalariaSiteData.PAGES
                    .filter { File(outputDir, it).isFile }
                    .associateWith { File(outputDir, it).readText() }
            val undefined =
                I18nKeyAudit.audit(baked, listOf(dictionary.readText()), TalariaSiteData.REFERENCE_LANGUAGES)
            assert(undefined.isEmpty()) { "Raw i18n keys found: $undefined" }
        }

        Then("the deployment favicon contract is satisfied") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FaviconGuard().verify(projectDir)
            assert(result.isSuccess) { "Favicon source violations: ${result.violations}" }

            val baked = FaviconGuard().verifyBaked(outputDir)
            assert(baked.isSuccess) { "Baked favicon violations: ${baked.violations}" }
        }

        Then("no template source is kept outside the thyme convention") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val wrong =
                TemplateExtensionAudit.audit(
                    sourceDir.resolve("templates"),
                    TalariaSiteData.TEMPLATE_EXTENSION,
                )
            assert(wrong.isEmpty()) { "Non-thyme template sources: $wrong" }
        }

        Then("the phone field carries the international dial-code selector") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val result = PhoneInputGuard().verify(sourceDir)
            assert(result.isSuccess) { "Phone input plumbing incomplete: ${result.missing}" }
        }

        Then("no source claims a regulated training organism status") {
            val result = ContentGuard().verify(sourceDir)
            assert(result.isSuccess) { "Forbidden training claims found: ${result.violations}" }
        }

        Then("every vitrine page carries its editorial sections") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val dictionary = sourceDir.resolve("assets/js/i18n.js")
            assert(dictionary.exists()) { "i18n dictionary not found: $dictionary" }
            val result = EditorialGuard().verify(sourceDir.resolve("templates"), dictionary)
            assert(result.isSuccess) { "Missing editorial sections: ${result.missing}" }
        }

        Then("the article and editorial templates are localized") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val dictionary = sourceDir.resolve("assets/js/i18n.js")
            assert(dictionary.exists()) { "i18n dictionary not found: $dictionary" }
            val templates = sourceDir.resolve("templates")
            val sources =
                TalariaSiteData.TEMPLATE_CONTRACTS.keys.associateWith { name ->
                    File(templates, name).takeIf { it.isFile }?.readText().orEmpty()
                }
            val missing =
                TemplateI18nAudit.audit(
                    sources,
                    TalariaSiteData.TEMPLATE_CONTRACTS,
                    listOf(dictionary.readText()),
                    TalariaSiteData.REFERENCE_LANGUAGES,
                )
            assert(missing.isEmpty()) { "Missing article template keys: $missing" }
        }

        Then("the baked pages meet the accessibility baseline") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val violations =
                TalariaSiteData.A11Y_PAGES.flatMap { page ->
                    val file = File(outputDir, page)
                    if (!file.isFile) {
                        emptyList()
                    } else {
                        scanStructural(file.readText(), TalariaSiteData.A11Y_RULES)
                            .filterNot { it.pass }
                            .map { "$page ${it.rule}: ${it.message}" }
                    }
                }
            assert(violations.isEmpty()) { "Accessibility violations: $violations" }
        }

        Then("the maquette mirrors the migrated site") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = MaquetteParityGuard().verify(projectDir)
            assert(result.isSuccess) { "Maquette parity violations: ${result.violations}" }
        }

        Then("the maquette mirrors every published image the site serves") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = MaquetteParityGuard().verify(projectDir)
            assert(result.isSuccess) { "Maquette parity violations: ${result.violations}" }

            val siteImg = projectDir.resolve("jbake/assets/img")
            val prototypeImg = projectDir.resolve("maquette/img")
            listOf("logo.png", "favicon.svg", "favicon-32.png", "og-image.png", "apple-touch-icon.png")
                .forEach { image ->
                    val asset = siteImg.resolve(image)
                    val prototype = prototypeImg.resolve(image)
                    assert(prototype.exists()) { "The maquette does not mirror the published image $image" }
                    assert(prototype.readBytes().contentEquals(asset.readBytes())) {
                        "The maquette image $image drifted from the published asset"
                    }
                }
            assert(!prototypeImg.resolve("talaria_logo.png").exists()) {
                "The raw logo export leaked into the maquette image inventory (US-4 scope)"
            }
        }

        Then("the bake excludes the raw brand sources and the obsolete tool") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val sourceDir = projectDir.resolve("jbake")

            // T-BRAND US-1' (S-082) — C-3: the derivation workshop (raw vector +
            // raster sources) is copied by JBake and served publicly unless its
            // folder is excluded. The `.jbakeignore` makes `directoryOnlyIfNotIgnored`
            // skip the whole `logo2/` folder; the obsolete pipeline is gone.
            assert(File(sourceDir, "assets/img/logo2/.jbakeignore").exists()) {
                "The derivation workshop must carry its .jbakeignore (raw-source-exposed)"
            }
            assert(!File(outputDir, "img/logo2").exists()) {
                "The derivation workshop leaked into the baked site"
            }
            assert(!File(outputDir, "img/talaria_logo.png").exists()) {
                "A raw logo export leaked into the baked site"
            }
            assert(!projectDir.resolve("tools/generate-brand-assets.sh").exists()) {
                "The obsolete brand derivation tool must be removed (US-1')"
            }

            val guard = FaviconGuard().verify(projectDir)
            assert(guard.isSuccess) { "Favicon source violations: ${guard.violations}" }
            val baked = FaviconGuard().verifyBaked(outputDir)
            assert(baked.isSuccess) { "Baked favicon violations: ${baked.violations}" }
        }

        Then("the brand book describes the identity the product ships") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = BrandBookGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Brand book violations (the reference drifted from the product): ${result.violations}"
            }
        }

        Then("the validate workflow triggers on a site-scoped push and runs the full check") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = CiContractGuard().verify(projectDir)
            assert(result.isSuccess) {
                "The validate workflow would not run the suite on push (S-084): ${result.violations}"
            }
        }

        Then("the deploy workflow smokes the live domain and fails when it serves a foreign site") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = PostDeploySmokeGuard().verify(projectDir)
            assert(result.isSuccess) {
                "The deploy workflow would not detect a clobbered site (T-DEPLOY-404 US-3): ${result.violations}"
            }
        }

        Then("the maquette ships every site module and wires the Firebase bootstrap") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = MaquetteParityGuard().verify(projectDir)
            assert(result.isSuccess) { "Maquette parity violations: ${result.violations}" }

            val firebaseApp = projectDir.resolve("maquette/js/firebase-app.js")
            assert(firebaseApp.exists()) { "The maquette does not ship the Firebase bootstrap module" }

            val indexHtml = projectDir.resolve("maquette/index.html").readText()
            assert(indexHtml.contains("js/firebase-config.local.js")) { "Maquette index does not load the config surface" }
            assert(indexHtml.contains("js/firebase-config.js")) { "Maquette index does not load firebase-config.js" }
            assert(indexHtml.contains("js/firebase-app.js")) { "Maquette index does not load firebase-app.js" }
        }

        Then("the Firebase order store implements the TALARIA.DB order surface") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FirebaseOrderStoreGuard().verify(projectDir)
            assert(result.isSuccess) { "Firebase order store violations: ${result.missing}" }

            val adapter = projectDir.resolve("maquette/js/firebase-order-store.js").readText()
            FirebaseOrderStoreGuard.PORT_SURFACE.forEach { member ->
                assert(adapter.contains(member)) { "The adapter does not expose $member" }
            }
            assert(adapter.contains(FirebaseOrderStoreGuard.ORDERS_COLLECTION)) {
                "The adapter does not target the ${FirebaseOrderStoreGuard.ORDERS_COLLECTION} collection"
            }
        }

        Then("the Firebase payment gateway sends the order to the checkout callable") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FirebasePaymentGatewayGuard().verify(projectDir)
            assert(result.isSuccess) { "Firebase payment gateway violations: ${result.missing}" }

            val adapter = projectDir.resolve("maquette/js/firebase-payment-gateway.js").readText()
            FirebasePaymentGatewayGuard.PORT_SURFACE.forEach { member ->
                assert(adapter.contains(member)) { "The gateway does not expose $member" }
            }
            assert(adapter.contains("'${FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE}'")) {
                "The gateway does not invoke the ${FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE} callable"
            }
        }

        Then("the order backend swaps to Firestore once bootstrapped and stays local otherwise") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = OrderBackendGuard().verify(projectDir)
            assert(result.isSuccess) { "Order backend violations: ${result.missing}" }

            val db = projectDir.resolve("maquette/js/db.js").readText()
            assert(db.contains("selectOrderBackend")) { "db.js does not select an order backend" }
            assert(db.contains(OrderBackendGuard.FIREBASE_STORE)) {
                "db.js does not delegate the order surface to ${OrderBackendGuard.FIREBASE_STORE}"
            }
        }

        Then("the order adapter reads orders by id and never lists nor writes them") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FirebaseOrderStoreGuard().verify(projectDir)
            assert(result.isSuccess) { "Order store violations: ${result.missing}" }

            val adapter = projectDir.resolve("maquette/js/firebase-order-store.js").readText()
            assert(adapter.contains("firestore.getDoc(")) {
                "The adapter no longer reads a single order by its known id"
            }
            assert(!Regex("""firestore\s*\.\s*(?:setDoc|addDoc)\s*\(""").containsMatchIn(adapter)) {
                "The adapter still writes orders from the client (D6 forbids it)"
            }
            assert(!Regex("""firestore\s*\.\s*(?:getDocs|query|where)\s*\(""").containsMatchIn(adapter)) {
                "The adapter still lists or queries the orders collection (D7 forbids it)"
            }
            assert(adapter.contains("fallback")) {
                "The adapter dropped the local fallback for the operations the rules deny"
            }

            val db = projectDir.resolve("maquette/js/db.js").readText()
            assert(db.contains("fallback: createLocalOrderBackend(")) {
                "db.js no longer injects the local backend as the adapter fallback"
            }
        }

        Then("the maquette carries the promoted design system") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = MaquetteDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }
        }

        Then("the site adopts the design system the maquette promotes") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = JbakeDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }

            val bakedIndex = File(outputDir, "index.html").readText()
            assert(bakedIndex.contains("stats-band")) { "Baked index lost the stats band marker" }
            assert(bakedIndex.contains("promise-grid")) { "Baked index lost the promise grid marker" }
        }

        Then("the catalogue page carries the promoted catalogue design system") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = JbakeDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }

            val bakedCatalogue = File(outputDir, "catalogue.html").readText()
            assert(bakedCatalogue.contains("catalogue-header")) { "Baked catalogue lost the page header marker" }
            assert(bakedCatalogue.contains("catalogue-tabs")) { "Baked catalogue lost the filter tabs marker" }
            assert(bakedCatalogue.contains("financing-grid")) { "Baked catalogue lost the financing grid marker" }
            assert(bakedCatalogue.contains("catalogue-card")) { "Baked catalogue does not render catalogue cards" }

            val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
            assert(stylesheet.contains(".catalogue-card")) { "The site stylesheet lost the catalogue card primitive" }
            assert(stylesheet.contains(".financing-grid")) { "The site stylesheet lost the financing grid primitive" }
        }

        Then("the support page carries the promoted support design system") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = JbakeDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }

            val bakedSupport = File(outputDir, "support.html").readText()
            assert(bakedSupport.contains("support-header")) { "Baked support lost the page header marker" }
            assert(bakedSupport.contains("support-layout")) { "Baked support lost the two-column layout marker" }
            assert(bakedSupport.contains("contact-form-card")) { "Baked support lost the contact form card marker" }
            assert(bakedSupport.contains("notes-card")) { "Baked support lost the notes card marker" }

            val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
            assert(stylesheet.contains(".support-layout")) { "The site stylesheet lost the support layout primitive" }
            assert(stylesheet.contains(".notes-card")) { "The site stylesheet lost the notes card primitive" }
        }

        Then("the transaction tunnel pages carry the promoted tunnel design system") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = JbakeDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }

            val tunnelPages = listOf("panier.html", "details.html", "suivi.html", "confirmation.html")
            tunnelPages.forEach { page ->
                val baked = File(outputDir, page).readText()
                assert(baked.contains("tunnel-header")) { "Baked $page lost the tunnel header marker" }
            }
            assert(File(outputDir, "panier.html").readText().contains("card-body")) {
                "Baked panier does not wrap its cards in card-body"
            }
            assert(File(outputDir, "suivi.html").readText().contains("card-body")) {
                "Baked suivi does not wrap its card in card-body"
            }
            assert(File(outputDir, "confirmation.html").readText().contains("card-body")) {
                "Baked confirmation does not wrap its card in card-body"
            }

            val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
            assert(stylesheet.contains(".tunnel-header")) { "The site stylesheet lost the tunnel header primitive" }
            assert(stylesheet.contains(".card-body")) { "The site stylesheet lost the card body primitive" }
            assert(stylesheet.contains(".mt-4")) { "The site stylesheet lost the mt-4 spacing utility" }
        }

        Then("the editorial pages carry the shared design system") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = JbakeDesignSystemGuard().verify(projectDir)
            assert(result.isSuccess) { "Design system violations: ${result.violations}" }

            val blog = File(outputDir, "blog.html").readText()
            assert(blog.contains("post-header")) { "Baked blog lost the post header marker" }
            assert(blog.contains("card-body")) { "Baked blog does not wrap its cards in card-body" }

            val contact = File(outputDir, "contact.html").readText()
            assert(contact.contains("contact-form-card")) { "Baked contact lost the form card primitive" }
            assert(contact.contains("toast")) { "Baked contact lost the success toast primitive" }

            val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
            assert(stylesheet.contains(".post-list")) { "The site stylesheet lost the post list primitive" }
        }

        Then("every supported language ships the localised catalogue") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val source = sourceDir.resolve("assets/js/i18n-content.js")
            assert(source.exists()) { "Catalogue dictionary not found: $source" }
            val missing =
                CatalogShapeAudit.audit(
                    source = source.readText(),
                    supportedLanguages = TalariaSiteData.SUPPORTED_LANGUAGES,
                    referenceLanguage = TalariaSiteData.REFERENCE_LANGUAGE,
                    marker = TalariaSiteData.CATALOG_MARKER,
                    listFields = TalariaSiteData.CATALOG_LIST_FIELDS,
                    moduleFields = TalariaSiteData.CATALOG_MODULE_FIELDS,
                )
            assert(missing.isEmpty()) { "Catalogue coverage violations: $missing" }
        }

        Then("every supported language covers the full reference translation floor") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val chrome = sourceDir.resolve("assets/js/i18n.js")
            val extra = sourceDir.resolve("assets/js/i18n-extra-langs.js")
            assert(chrome.exists()) { "i18n dictionary not found: $chrome" }
            assert(extra.exists()) { "i18n extra languages not found: $extra" }
            val missing =
                I18nCoverageAudit.audit(
                    listOf(chrome.readText(), extra.readText()),
                    TalariaSiteData.SUPPORTED_LANGUAGES,
                    TalariaSiteData.REFERENCE_LANGUAGE,
                )
            assert(missing.isEmpty()) { "Missing translations: ${missing.take(20)}" }
        }

        Then("the Firebase plumbing is wired and carries no committed project identity") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FirebaseConfigGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Firebase plumbing incomplete: missing=${result.missing} leaked=${result.leakedSecrets}"
            }

            val footerHtml = File(outputDir, "index.html").readText()
            assert(footerHtml.contains("js/firebase-config.js")) { "Baked page does not load firebase-config.js" }
            assert(footerHtml.contains("js/firebase-app.js")) { "Baked page does not load firebase-app.js" }

            val placeholder = outputDir.resolve("js/firebase-config.local.js")
            assert(placeholder.exists()) { "Baked site is missing the firebase-config.local.js injection surface" }
            assert(!placeholder.readText().contains("AIza")) { "Baked placeholder carries a committed API key" }
        }

        Then("every baked page ships a usable mobile navigation disclosure") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val result = ResponsiveGuard().verify(projectDir)
            assert(result.isSuccess) { "Responsive violations: ${result.violations}" }

            val bakedPages =
                listOf(
                    "index.html",
                    "catalogue.html",
                    "details.html",
                    "panier.html",
                    "suivi.html",
                    "confirmation.html",
                    "support.html",
                )
            val bakedHeader = File(outputDir, "js/header.js").readText()
            assert(bakedHeader.contains("createNavDisclosure")) {
                "The baked header module lost the pure disclosure controller"
            }
            assert(bakedHeader.contains("""aria-controls="main-nav"""")) {
                "The baked header module does not wire the toggle to the nav panel"
            }
            bakedPages.forEach { page ->
                val html = File(outputDir, page).readText()
                assert(html.contains("js/header.js")) { "Baked $page does not load the shared header module" }
            }
        }

        Then("the responsive contract holds on the maquette and the baked site") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            val responsive = ResponsiveGuard().verify(projectDir)
            assert(responsive.isSuccess) { "Responsive violations: ${responsive.violations}" }

            listOf("--bp-sm", "--bp-md", "--bp-lg").forEach { token ->
                assert(maquette.contains(token)) { "The responsive scale lost $token" }
            }
            assert(maquette.contains(".nav-toggle")) {
                "The maquette lost the hamburger toggle selector"
            }
            assert(maquette.contains(".main-nav.open")) {
                "The maquette lost the open panel state — the nav can no longer be revealed"
            }
        }

        Then("the contact forms carry the hardened plumbing with a visible success toast") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = ContactFormGuard().verify(projectDir)
            assert(result.isSuccess) { "Contact form violations: ${result.violations}" }

            val bakedContact = File(outputDir, "contact.html").readText()
            assert(bakedContact.contains("""id="contact-success-message"""")) {
                "The baked contact page lost its success toast mount"
            }
        }

        Then("the contact form is armed with the Turnstile anti-bot gate without a committed key") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = ContactFormGuard().verify(projectDir)
            assert(result.isSuccess) { "Contact form violations: ${result.violations}" }

            listOf("contact.html", "support.html").forEach { page ->
                val html = File(outputDir, page).readText()
                assert(html.contains("""id="cf-turnstile-mount"""")) {
                    "Baked $page lost the Turnstile widget mount"
                }
                assert(html.contains("""name="cf_turnstile_token"""")) {
                    "Baked $page lost the Turnstile token field"
                }
                assert(html.contains("js/turnstile.js")) {
                    "Baked $page does not load the Turnstile wiring module"
                }
            }

            val placeholder = File(outputDir, "js/turnstile-config.local.js").readText()
            assert(!Regex("""0x[A-Za-z0-9]{10,}""").containsMatchIn(placeholder)) {
                "The baked Turnstile placeholder carries a committed site key"
            }
        }

        Then("the same-page language switch is delegated to the shared module without forking") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val prototype =
                projectDir.resolve("maquette/js/lang-switch.js").takeIf { it.isFile }?.readText()
            val asset =
                projectDir.resolve("jbake/assets/js/lang-switch.js").takeIf { it.isFile }?.readText()
            val parity = LangSwitchClientParity.verify(prototype, asset)
            assert(parity.isSuccess) { "Language-switch parity violations: ${parity.violations}" }

            val module = projectDir.resolve("maquette/js/lang-switch.js").readText()
            assert(module.contains("resolveLangPath")) {
                "The language-switch module lost the pure resolver replaying the shared vectors"
            }

            val header = projectDir.resolve("maquette/js/header.js").readText()
            assert(header.contains("LANG_SWITCH")) {
                "The header no longer delegates the switch to the shared language-switch module"
            }
            assert(!header.contains("opt.addEventListener(\"click\"")) {
                "The header kept its bespoke per-option handler instead of delegating (split-brain)"
            }

            val footer = projectDir.resolve("jbake/templates/footer.thyme").readText()
            assert(footer.contains("js/lang-switch.js")) {
                "The baked site does not load the shared language-switch module"
            }
        }

        Then("the Firestore contract governs the orders and contact_messages collections") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FirestoreContractGuard().verify(projectDir)
            assert(result.isSuccess) { "Firestore contract violations: ${result.violations}" }

            val rules = File(projectDir, FirestoreContractGuard.RULES_FILE).readText()
            val declared = FirestoreContractGuard.declaredCollections(rules)
            FirestoreContractGuard.KNOWN_COLLECTIONS.forEach { collection ->
                assert(collection in declared) { "The Firestore rules do not govern $collection" }
            }

            val ordersBlock = FirestoreContractGuard.ruleBlock(rules, FirestoreContractGuard.ORDERS).orEmpty()
            assert(Regex("""allow\s+list\s*:\s*if\s+false\s*;""").containsMatchIn(ordersBlock)) {
                "The orders rules let a browser list the collection (decision D7 forbids it)"
            }
            assert(!Regex("""allow\s+read\b""").containsMatchIn(ordersBlock)) {
                "The orders rules use a broad read grant that covers list as well as get"
            }
            assert(Regex("""allow\s+get\s*:\s*if\s+true\s*;""").containsMatchIn(ordersBlock)) {
                "The confirmation page can no longer read its own order by id"
            }

            val orderStore = File(projectDir, "maquette/js/firebase-order-store.js").readText()
            assert(FirestoreContractGuard.clientCollections(orderStore).contains(FirestoreContractGuard.ORDERS)) {
                "The order store does not target the orders collection"
            }
        }

        Then("the content panels are stacked, never hidden, on small screens") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            listOf(".hero-panel", ".audience-visual").forEach { panel ->
                assert(!Regex("""$panel\s*\{[^}]*display\s*:\s*none""").containsMatchIn(maquette)) {
                    "$panel is hidden on small screens instead of being stacked (constat C-3)"
                }
            }

            val indexHtml = File(outputDir, "index.html").readText()
            assert(indexHtml.contains("hero-panel")) { "The baked index lost the hero panel markup" }
            assert(indexHtml.contains("audience-visual")) { "The baked index lost the audience visual markup" }
        }

        Then("the audience pills and the steps share one vertical axis on the stacked column") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            assert(!Regex("""\.audience-pill:nth-child\(even\)\s*\{[^}]*align-self\s*:\s*flex-end""").containsMatchIn(maquette)) {
                "The audience pills keep a zig-zag — every pill must share the same left edge at every width (pilot S-069)"
            }
            assert(Regex("""\.steps\s*\{[^}]*grid-template-columns\s*:\s*minmax\(0,\s*1fr\)""").containsMatchIn(maquette)) {
                "The steps grid keeps an implicit min-content floor and overflows a 320px viewport"
            }
            assert(!Regex("""\.step\s*\{[^}]*flex-direction\s*:\s*row""").containsMatchIn(maquette)) {
                "A step is a row, so its body text lands beside the title instead of under it"
            }

            val indexHtml = File(outputDir, "index.html").readText()
            assert(indexHtml.contains("audience-pill")) { "The baked index lost the audience pills" }
            assert(indexHtml.contains("step-icon")) { "The baked index lost the step icons" }
        }

        Then("the breakpoint scale is free of orphan values and every grid fits a 320px viewport") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            val maxWidths =
                Regex("""@media\s*\(max-width:\s*(\d+)px""")
                    .findAll(maquette)
                    .map { it.groupValues[1].toInt() }
                    .toSet()
            assert(maxWidths.all { it == 600 || it == 760 || it == 900 }) {
                "Orphan breakpoints outside the documented scale: ${maxWidths - setOf(600, 760, 900)}"
            }

            val fixedTracks =
                Regex("""minmax\(\s*(\d+)px\s*,\s*1fr\s*\)""")
                    .findAll(maquette)
                    .map { it.groupValues[1].toInt() }
                    .toList()
            assert(fixedTracks.all { it <= 272 }) {
                "Fixed grid tracks that overflow a 320px viewport: ${fixedTracks.filter { it > 272 }}"
            }

            assert(maquette.contains(".stats-inner { grid-template-columns: 1fr; }")) {
                "The three stats must stack at the small breakpoint instead of leaving an orphan cell"
            }
        }
        Then("the baked header fits a 320px viewport without clipping its language menu") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            // Strip comments: the guard's KDoc quotes the banned rule (a comment is
            // never a live rule — same tool as the guard, lesson S-068).
            val rules = ResponsiveGuard.stripComments(maquette)
            assert(!Regex("""\.header-inner\s*\{[^}]*overflow\s*:\s*hidden""").containsMatchIn(rules)) {
                "The header-inner clip cuts the absolutely positioned language menu (C-6)"
            }

            listOf(
                """\.brand-text\s*\{[^}]*display\s*:\s*none""",
                """\.lang-btn\s*\{[^}]*font-size\s*:\s*0\.75rem""",
            ).forEach { reduction ->
                assert(Regex(reduction).containsMatchIn(rules)) {
                    "The mobile header dropped a reduction — the flex row overflows 320px again: $reduction"
                }
            }
        }

        Then("every baked page carries the responsive viewport and mounts the mobile disclosure") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val bakedPages =
                listOf(
                    "index.html",
                    "catalogue.html",
                    "details.html",
                    "panier.html",
                    "suivi.html",
                    "confirmation.html",
                    "support.html",
                )
            bakedPages.forEach { page ->
                val html = File(outputDir, page).readText()
                assert(html.contains("""name="viewport"""")) {
                    "Baked $page lost the responsive viewport meta — every breakpoint is dead on a phone"
                }
                assert(html.contains("js/header.js")) {
                    "Baked $page no longer loads the shared header that injects the mobile disclosure"
                }
            }

            val maquette = MaquetteDesignSystemGuard().verify(projectDir)
            assert(maquette.isSuccess) { "Prototype design system violations: ${maquette.violations}" }

            val site = JbakeDesignSystemGuard().verify(projectDir)
            assert(site.isSuccess) { "Site design system violations: ${site.violations}" }
        }

        Then("the baked header is pinned and every page mounts it") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val result = FixedHeaderGuard().verifyBaked(outputDir)
            assert(result.isSuccess) { "Fixed header violations after bake: ${result.violations}" }

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            assert(Regex("""\.site-header\s*\{[^}]*position\s*:\s*fixed""").containsMatchIn(maquette)) {
                "The maquette no longer pins the header with position: fixed (constat C-2)"
            }
            assert(!Regex("""\.site-header\s*\{[^}]*position\s*:\s*sticky""").containsMatchIn(maquette)) {
                "The maquette fell back to position: sticky, confined by the fragment wrapper (constat C-3)"
            }
            assert(Regex("""body\s*\{[^}]*padding-top\s*:\s*var\(\s*--navbar-height\s*\)""").containsMatchIn(maquette)) {
                "The maquette body no longer reserves the fixed header height"
            }

            listOf(
                "index.html",
                "catalogue.html",
                "details.html",
                "panier.html",
                "suivi.html",
                "confirmation.html",
                "support.html",
            ).forEach { page ->
                val html = File(outputDir, page).readText()
                assert(html.contains("""id="site-header"""")) {
                    "The baked $page lost the #site-header mount the injected nav needs"
                }
            }
        }

        Then("the baked brand hands the site name back to the nav on scroll") {
            assert(ovenErrors.isEmpty()) { "Bake errors: $ovenErrors" }
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile

            val result = BrandScrollGuard().verifyBaked(outputDir)
            assert(result.isSuccess) { "Brand scroll violations after bake: ${result.violations}" }

            val maquette = projectDir.resolve("maquette/css/style.css").readText()
            val site = sourceDir.resolve("assets/css/style.css").readText()
            assert(maquette == site) { "The site stylesheet drifted from the maquette source" }

            assert(Regex("""body:has\(\.brand-hero\)\s+\.brand-text\s*\{[^}]*opacity\s*:\s*0""").containsMatchIn(maquette)) {
                "The maquette brand text is no longer hidden at the top, scoped to the home (constat C-4)"
            }
            assert(!Regex("""(?:^|[},])\s*\.brand-text\s*\{[^}]*opacity\s*:\s*0""").containsMatchIn(maquette)) {
                "The maquette hides the brand name on every page (catalogue, panier, suivi…) — the name must stay visible there"
            }
            assert(maquette.contains("""html[dir="rtl"] .brand""")) {
                "The maquette lost the RTL brand rule (name to the left of the icon)"
            }

            val nav = sourceDir.resolve("assets/js/nav.js").readText()
            assert(nav.contains("BrandVisibilityManager")) {
                "The nav module no longer carries the reference brand visibility manager"
            }
            assert(!nav.contains("NavTitleSwapper")) {
                "The bugged NavTitleSwapper is back (constat C-4)"
            }
            assert(nav.contains(".brand-text")) {
                "The nav module no longer fades the .brand-text name"
            }

            val indexHtml = File(outputDir, "index.html").readText()
            assert(indexHtml.contains("brand-hero")) {
                "The baked home lost the dedicated brand hero carrying the site name"
            }

            // EPIC T-BRAND — the nav brand shows the real logo image, the logo asset
            // is baked, the head carries apple-touch + og:image, and the draft folder
            // is excluded from the site (JBake ignore).
            val headerJs = sourceDir.resolve("assets/js/header.js").readText()
            assert(headerJs.contains("<img class=\"brand-mark\" src=\"\${SCRIPT_BASE}../img/logo.png\"")) {
                "The shared header.js no longer renders the brand logo image (EPIC T-BRAND)"
            }
            assert(File(outputDir, "img/logo.png").exists()) {
                "The baked site is missing the brand logo asset"
            }
            assert(File(outputDir, "img/favicon-32.png").exists()) {
                "The baked site is missing the PNG favicon"
            }
            assert(File(outputDir, "img/favicon.svg").exists()) {
                "The baked site is missing the SVG favicon (EPIC T-BRAND-FAVICON2)"
            }
            assert(indexHtml.contains("""<link rel="icon" type="image/svg+xml"""")) {
                "The baked home head is missing the SVG favicon link"
            }
            assert(File(outputDir, "img/apple-touch-icon.png").exists()) {
                "The baked site is missing the apple-touch icon"
            }
            assert(File(outputDir, "img/og-image.png").exists()) {
                "The baked site is missing the OpenGraph image"
            }
            assert(indexHtml.contains("apple-touch-icon") && indexHtml.contains("og:image")) {
                "The baked home head is missing the apple-touch / og:image tags"
            }
            assert(File(outputDir, "img/draft").let { !it.exists() }) {
                "The draft favicon/logo folder leaked into the baked site (.jbakeignore)"
            }
        }

        Then("the favicon contract holds on the source and the baked site") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = FaviconGuard().verify(projectDir)
            assert(result.isSuccess) { "Favicon source violations: ${result.violations}" }

            val baked = FaviconGuard().verifyBaked(outputDir)
            assert(baked.isSuccess) { "Baked favicon violations: ${baked.violations}" }
        }

        Then("the publication target is exclusive and carries the canonical domain") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = PublicationTargetGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Publication target violations (the 404 root cause): ${result.violations}"
            }
        }

        Then("the checkout Cloud Function prices the order server-side and persists it") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = CheckoutFunctionGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Checkout function violations (the server must be the price authority): ${result.violations}"
            }

            val catalog = projectDir.resolve(CheckoutFunctionGuard.CATALOG_MODULE).readText()
            CheckoutFunctionGuard.FUNCTION_SURFACE.forEach { member ->
                assert(catalog.contains(member)) { "The canonical catalogue does not expose $member" }
            }
            assert(catalog.contains("'") || catalog.contains("\"")) {
                "The canonical catalogue must be a JS module the entry point can require"
            }

            val entry = projectDir.resolve(CheckoutFunctionGuard.ENTRY_POINT).readText()
            assert(entry.contains("'${FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE}'")) {
                "The entry point does not register the ${FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE} callable"
            }
            assert(entry.contains("'${FirestoreContractGuard.ORDERS}'")) {
                "The entry point does not persist into the ${FirestoreContractGuard.ORDERS} collection"
            }
        }

        Then("the suivi Cloud Function looks orders up by id or contact and reads the orders collection") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = TrackFunctionGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Track function violations (suivi must read orders without a public listing): ${result.violations}"
            }

            val track = projectDir.resolve(TrackFunctionGuard.TRACK_MODULE).readText()
            TrackFunctionGuard.TRACK_SURFACE.forEach { member ->
                assert(track.contains(member)) { "The tracking module does not expose $member" }
            }

            val entry = projectDir.resolve(TrackFunctionGuard.ENTRY_POINT).readText()
            assert(entry.contains("'${TrackFunctionGuard.SUIVI_CALLABLE}'")) {
                "The entry point does not register the ${TrackFunctionGuard.SUIVI_CALLABLE} callable"
            }
            assert(entry.contains("'${FirestoreContractGuard.ORDERS}'")) {
                "The suivi entry point does not read the ${FirestoreContractGuard.ORDERS} collection"
            }
        }

        Then("the contact Cloud Function watches contact_messages and sends the notification by email") {
            val projectDir = File(System.getProperty("talaria.projectDir", ".")).absoluteFile
            val result = ContactFunctionGuard().verify(projectDir)
            assert(result.isSuccess) {
                "Contact function violations (the site must be notified of new messages): ${result.violations}"
            }

            val builder = projectDir.resolve(ContactFunctionGuard.BUILDER_MODULE).readText()
            ContactFunctionGuard.BUILDER_SURFACE.forEach { member ->
                assert(builder.contains(member)) { "The notification builder does not expose $member" }
            }

            val entry = projectDir.resolve(ContactFunctionGuard.ENTRY_POINT).readText()
            assert(entry.contains(ContactFunctionGuard.CONTACT_TRIGGER)) {
                "The entry point does not register the ${ContactFunctionGuard.CONTACT_TRIGGER} trigger"
            }
            assert(entry.contains("'${FirestoreContractGuard.CONTACT_MESSAGES}/{docId}'")) {
                "The entry point does not watch the ${FirestoreContractGuard.CONTACT_MESSAGES} collection"
            }
        }
    }
}
