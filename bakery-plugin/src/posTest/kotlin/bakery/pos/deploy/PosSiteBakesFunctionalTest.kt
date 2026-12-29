package bakery.pos.deploy

import bakery.a11y.scanStructural
import bakery.i18n.client.CatalogShapeAudit
import bakery.i18n.client.I18nCoverageAudit
import bakery.i18n.client.I18nKeyAudit
import bakery.verify.BakedArtifactManifest
import bakery.verify.LinkIntegrityAudit
import bakery.verify.TemplateExtensionAudit
import org.assertj.core.api.Assertions.assertThat
import org.jbake.app.Oven
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

@Suppress("DEPRECATION")
@Tag("site")
class PosSiteBakesFunctionalTest {
    private val projectDir: File = File(System.getProperty("site.projectDir", ".")).absoluteFile
    private val sourceDir: File = projectDir.resolve("jbake")
    private val tempDir: File = File(System.getProperty("java.io.tmpdir"), "talaria-bake-test-${System.nanoTime()}")

    @AfterEach
    fun cleanup() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `bake produces all pages and assets from the deployment contract`() {
        assertThat(sourceDir).exists()

        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val missing =
            BakedArtifactManifest(
                PosSiteData.MANIFEST_PAGES,
                PosSiteData.MANIFEST_ASSETS,
            ).missing(tempDir)

        assertThat(missing)
            .withFailMessage("Missing files after bake: $missing")
            .isEmpty()
    }

    @Test
    fun `baked index page references the stylesheet`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val indexHtml = tempDir.resolve("index.html")
        assertThat(indexHtml).exists()

        val html = indexHtml.readText()
        assertThat(html).contains("css/style.css")
    }

    @Test
    fun `baked support page contains the contact form and its plumbing`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val supportHtml = tempDir.resolve("support.html")
        assertThat(supportHtml).exists()

        val html = supportHtml.readText()
        assertThat(html).contains("id=\"contact-form\"")
        assertThat(html).contains("name=\"hp_name\"")
        assertThat(html).contains("name=\"email\"")
        assertThat(html).doesNotContain("name=\"subject\"")
        assertThat(html).contains("js/contact.js")

        val contactJs = tempDir.resolve("js/contact.js")
        assertThat(contactJs).exists()
        assertThat(contactJs.readText()).contains("hp_name")
    }

    @Test
    fun `baked pages are rendered from Thymeleaf fragments, not FreeMarker directives`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val indexHtml = tempDir.resolve("index.html")
        assertThat(indexHtml).exists()

        val html = indexHtml.readText()
        assertThat(html).doesNotContain("<#include")
        assertThat(html).doesNotContain("<#list")
        assertThat(html).contains("id=\"site-header\"")
        assertThat(html).contains("id=\"site-footer\"")
        assertThat(html).contains("js/header.js")
        assertThat(html).contains("js/i18n.js")
    }

    @Test
    fun `baked navigation exposes no dead internal link`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val dead = LinkIntegrityAudit.audit(tempDir, PosSiteData.LINK_PAGES)

        assertThat(dead)
            .withFailMessage("Dead links after bake: $dead")
            .isEmpty()
    }

    @Test
    fun `baked pages expose no raw i18n key`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val dictionary = sourceDir.resolve("assets/js/i18n.js")
        assertThat(dictionary).exists()

        val baked =
            PosSiteData.PAGES
                .filter { tempDir.resolve(it).isFile }
                .associateWith { tempDir.resolve(it).readText() }
        val undefined =
            I18nKeyAudit.audit(baked, listOf(dictionary.readText()), PosSiteData.REFERENCE_LANGUAGES)

        assertThat(undefined)
            .withFailMessage("Raw i18n keys after bake: $undefined")
            .isEmpty()
    }

    @Test
    fun `template sources follow the workspace thyme convention after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val wrong =
            TemplateExtensionAudit.audit(
                sourceDir.resolve("templates"),
                PosSiteData.TEMPLATE_EXTENSION,
            )

        assertThat(wrong)
            .withFailMessage("Non-thyme template sources: $wrong")
            .isEmpty()
    }

    @Test
    fun `baked pages carry the international dial-code selector plumbing`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val contactHtml = tempDir.resolve("contact.html")
        assertThat(contactHtml).exists()
        val html = contactHtml.readText()
        assertThat(html).contains("intlTelInput.css")
        assertThat(html).contains("intlTelInput.min.js")
        assertThat(html).contains("js/phone-input.js")

        val phoneModule = tempDir.resolve("js/phone-input.js")
        assertThat(phoneModule).exists()
        assertThat(phoneModule.readText()).contains("initialCountry")

        val phoneFormat = tempDir.resolve("js/phone-format.js")
        assertThat(phoneFormat).exists()
        assertThat(phoneFormat.readText()).contains("E164")

        val guard = PhoneInputGuard()
        val result = guard.verify(sourceDir)
        assertThat(result.isSuccess)
            .withFailMessage("Phone input plumbing incomplete: ${result.missing}")
            .isTrue
    }

    @Test
    fun `vitrine pages carry their editorial substance after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val dictionary = sourceDir.resolve("assets/js/i18n.js")
        assertThat(dictionary).exists()

        val result = EditorialGuard().verify(sourceDir.resolve("templates"), dictionary)

        assertThat(result.isSuccess)
            .withFailMessage("Missing editorial sections: ${result.missing}")
            .isTrue

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("index.promise.title")
        assertThat(indexHtml).contains("index.audience.title")
        assertThat(indexHtml).contains("index.outcomes.title")
    }

    @Test
    fun `baked pages meet the WCAG baseline after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val violations =
            PosSiteData.A11Y_PAGES.flatMap { page ->
                val file = tempDir.resolve(page)
                if (!file.isFile) {
                    emptyList()
                } else {
                    scanStructural(file.readText(), PosSiteData.A11Y_RULES)
                        .filterNot { it.pass }
                        .map { "$page ${it.rule}: ${it.message}" }
                }
            }

        assertThat(violations)
            .withFailMessage("Accessibility violations after bake: $violations")
            .isEmpty()
    }

    @Test
    fun `baked pages claim to be a training seller, not a Qualiopi organism`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = ContentGuard().verify(sourceDir)

        assertThat(result.isSuccess)
            .withFailMessage("Forbidden training claims found: ${result.violations}")
            .isTrue

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).doesNotContain("Qualiopi")
    }

    @Test
    fun `the maquette stays at the cutting edge of the migrated site`() {
        assertThat(sourceDir).exists()

        val result = MaquetteParityGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Maquette parity violations: ${result.violations}")
            .isTrue

        val supportHtml = projectDir.resolve("maquette/support.html")
        assertThat(supportHtml).exists()
        assertThat(supportHtml.readText()).contains("id=\"contact-form\"")
        assertThat(supportHtml.readText()).contains("js/phone-input.js")
    }

    @Test
    fun `the site adopts the design system the maquette promotes after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = JbakeDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("stats-band")
        assertThat(indexHtml).contains("promise-grid")

        val stylesheet = sourceDir.resolve("assets/css/style.css")
        assertThat(stylesheet.readText()).isEqualTo(projectDir.resolve("maquette/css/style.css").readText())
    }

    @Test
    fun `the i18n dictionaries cover every reference key in the 22 supported languages`() {
        val chrome = sourceDir.resolve("assets/js/i18n.js")
        val extra = sourceDir.resolve("assets/js/i18n-extra-langs.js")
        assertThat(chrome).exists()
        assertThat(extra).exists()

        val missing =
            I18nCoverageAudit.audit(
                listOf(chrome.readText(), extra.readText()),
                PosSiteData.SUPPORTED_LANGUAGES,
                PosSiteData.REFERENCE_LANGUAGE,
            )

        assertThat(missing)
            .withFailMessage("Missing translations: ${missing.take(20)}")
            .isEmpty()
    }

    @Test
    fun `the maquette carries the promoted design system after the real bake`() {
        assertThat(sourceDir).exists()

        val result = MaquetteDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue

        val indexHtml = projectDir.resolve("maquette/index.html").readText()
        assertThat(indexHtml).contains("stats-band")
        assertThat(indexHtml).contains("promise-grid")

        val stylesheet = projectDir.resolve("maquette/css/style.css").readText()
        assertThat(stylesheet).contains("--indigo")
        assertThat(stylesheet).contains("Sora")
    }

    @Test
    fun `the catalogue page carries the promoted catalogue design system after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = JbakeDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue

        val catalogueHtml = tempDir.resolve("catalogue.html").readText()
        assertThat(catalogueHtml).contains("catalogue-header")
        assertThat(catalogueHtml).contains("catalogue-tabs")
        assertThat(catalogueHtml).contains("financing-grid")

        val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(stylesheet).contains(".catalogue-card")
        assertThat(stylesheet).contains(".financing-grid")
    }

    @Test
    fun `the support page carries the promoted support design system after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = JbakeDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue

        val supportHtml = tempDir.resolve("support.html").readText()
        assertThat(supportHtml).contains("support-header")
        assertThat(supportHtml).contains("support-layout")
        assertThat(supportHtml).contains("contact-form-card")
        assertThat(supportHtml).contains("notes-card")

        val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(stylesheet).contains(".support-layout")
        assertThat(stylesheet).contains(".notes-card")
    }

    @Test
    fun `the transaction tunnel pages carry the promoted tunnel design system after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = JbakeDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue

        val tunnelPages = listOf("panier.html", "details.html", "suivi.html", "confirmation.html")
        tunnelPages.forEach { page ->
            val baked = tempDir.resolve(page).readText()
            assertThat(baked).contains("tunnel-header")
        }
        assertThat(tempDir.resolve("panier.html").readText()).contains("card-body")
        assertThat(tempDir.resolve("suivi.html").readText()).contains("card-body")
        assertThat(tempDir.resolve("confirmation.html").readText()).contains("card-body")

        val stylesheet = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(stylesheet).contains(".tunnel-header")
        assertThat(stylesheet).contains(".card-body")
        assertThat(stylesheet).contains(".mt-4")
    }

    @Test
    fun `every supported language ships the localised catalogue after the real bake`() {
        assertThat(sourceDir).exists()

        val catalogue = sourceDir.resolve("assets/js/i18n-content.js")
        assertThat(catalogue).exists()

        val missing =
            CatalogShapeAudit.audit(
                source = catalogue.readText(),
                supportedLanguages = PosSiteData.SUPPORTED_LANGUAGES,
                referenceLanguage = PosSiteData.REFERENCE_LANGUAGE,
                marker = PosSiteData.CATALOG_MARKER,
                listFields = PosSiteData.CATALOG_LIST_FIELDS,
                moduleFields = PosSiteData.CATALOG_MODULE_FIELDS,
            )

        assertThat(missing)
            .withFailMessage("Catalogue coverage violations: $missing")
            .isEmpty()

        val prototyped = projectDir.resolve("maquette/js/i18n-content.js").readText()
        assertThat(prototyped).isEqualTo(catalogue.readText())
    }

    @Test
    fun `the maquette mirrors every published image the site serves`() {
        assertThat(sourceDir).exists()

        val result = MaquetteParityGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Maquette parity violations: ${result.violations}")
            .isTrue

        val siteImg = sourceDir.resolve("assets/img")
        val prototypeImg = projectDir.resolve("maquette/img")
        listOf("logo.png", "favicon.svg", "favicon-32.png", "og-image.png", "apple-touch-icon.png")
            .forEach { image ->
                assertThat(prototypeImg.resolve(image))
                    .withFailMessage("The maquette does not mirror the published image $image")
                    .exists()
                assertThat(prototypeImg.resolve(image).readBytes())
                    .withFailMessage("The maquette image $image drifted from the published asset")
                    .isEqualTo(siteImg.resolve(image).readBytes())
            }

        // The raw brand sources stay site-only (US-4 scope): the prototype ships the
        // served assets, never the derivation working files.
        assertThat(prototypeImg.resolve("talaria_logo.png"))
            .withFailMessage("The raw logo export leaked into the maquette image inventory")
            .doesNotExist()
    }

    @Test
    fun `the maquette carries the firebase bootstrap the site runs`() {
        assertThat(sourceDir).exists()

        val prototypeBootstrap = projectDir.resolve("maquette/js/firebase-app.js")
        val siteBootstrap = sourceDir.resolve("assets/js/firebase-app.js")
        assertThat(prototypeBootstrap).exists()
        assertThat(prototypeBootstrap.readText()).isEqualTo(siteBootstrap.readText())

        val indexHtml = projectDir.resolve("maquette/index.html")
        assertThat(indexHtml.readText()).contains("js/firebase-config.local.js")
        assertThat(indexHtml.readText()).contains("js/firebase-config.js")
        assertThat(indexHtml.readText()).contains("js/firebase-app.js")

        val result = MaquetteParityGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Maquette parity violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `the Firestore order store mirrors the TALARIA DB order surface`() {
        val result = FirebaseOrderStoreGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firebase order store violations: ${result.missing}")
            .isTrue

        val adapter = projectDir.resolve("maquette/js/firebase-order-store.js")
        assertThat(adapter).exists()
        assertThat(adapter.readText()).contains("createFirebaseOrderStore")
        assertThat(adapter.readText()).contains(FirebaseOrderStoreGuard.ORDERS_COLLECTION)
    }

    @Test
    fun `the order backend swaps db js to Firestore without breaking the local fallback`() {
        val result = OrderBackendGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Order backend violations: ${result.missing}")
            .isTrue

        val prototype = projectDir.resolve("maquette/js/db.js").readText()
        val asset = projectDir.resolve("jbake/assets/js/db.js").readText()
        assertThat(asset).isEqualTo(prototype)
        assertThat(prototype).contains("selectOrderBackend")
        assertThat(prototype).contains(OrderBackendGuard.FIREBASE_STORE)

        val bootstrap = projectDir.resolve("maquette/js/firebase-app.js").readText()
        assertThat(bootstrap).contains("getDocs")
        assertThat(bootstrap).contains("firestore:")
    }

    @Test
    fun `baked site wires the Firebase bootstrap without a committed project identity`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("js/firebase-config.js")
        assertThat(indexHtml).contains("js/firebase-app.js")

        val placeholder = tempDir.resolve("js/firebase-config.local.js")
        assertThat(placeholder).exists()
        assertThat(placeholder.readText()).contains("__FIREBASE_CONFIG__")
        assertThat(placeholder.readText()).doesNotContain("AIza")

        val result = FirebaseConfigGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Firebase plumbing incomplete: missing=${result.missing} leaked=${result.leakedSecrets}")
            .isTrue
    }

    @Test
    fun `the Firebase checkout gateway mirrors the talaria orders payment surface`() {
        val result = FirebasePaymentGatewayGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firebase payment gateway violations: ${result.missing}")
            .isTrue

        val gateway = projectDir.resolve("maquette/js/firebase-payment-gateway.js")
        assertThat(gateway).exists()
        assertThat(gateway.readText()).contains("createFirebasePaymentGateway")
        assertThat(gateway.readText()).contains(FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE)
    }

    @Test
    fun `the baked header ships the mobile navigation disclosure`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val header = tempDir.resolve("js/header.js").readText()
        assertThat(header).contains("createNavDisclosure")
        assertThat(header).contains("""aria-controls="main-nav"""")
        assertThat(header).contains("nav.menu")

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("js/header.js")
    }

    @Test
    fun `the responsive contract holds after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = ResponsiveGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Responsive violations: ${result.violations}")
            .isTrue

        val maquette = projectDir.resolve("maquette/css/style.css").readText()
        val site = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(site).isEqualTo(maquette)

        assertThat(maquette).contains("--bp-sm")
        assertThat(maquette).contains("--bp-md")
        assertThat(maquette).contains("--bp-lg")
        assertThat(maquette).contains(".nav-toggle")
        assertThat(maquette).contains(".main-nav.open")
        assertThat(maquette).contains(".sr-only")
    }

    @Test
    fun `the baked stylesheet carries only the documented breakpoint scale`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val site = sourceDir.resolve("assets/css/style.css").readText()
        val maxWidths =
            Regex("""@media\s*\(max-width:\s*(\d+)px""")
                .findAll(site)
                .map { it.groupValues[1].toInt() }
                .toSet()

        assertThat(maxWidths)
            .withFailMessage("Orphan breakpoints in the baked stylesheet: $maxWidths")
            .isSubsetOf(600, 760, 900)
    }

    @Test
    fun `the baked grid tracks never overflow a 320px viewport`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val site = sourceDir.resolve("assets/css/style.css").readText()
        val fixedTracks =
            Regex("""minmax\(\s*(\d+)px\s*,\s*1fr\s*\)""")
                .findAll(site)
                .map { it.groupValues[1].toInt() }
                .toList()

        assertThat(fixedTracks)
            .withFailMessage("Fixed grid tracks that overflow at 320px: $fixedTracks")
            .allMatch { it <= 272 }
    }

    @Test
    fun `the baked header fits a 320px viewport without clipping its language menu`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val maquette = projectDir.resolve("maquette/css/style.css").readText()
        val site = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(site).isEqualTo(maquette)

        val result = ResponsiveGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Responsive violations: ${result.violations}")
            .isTrue

        // Assert on the comment-stripped stylesheet: the guard's own KDoc quotes the
        // banned rule, and a rule cited in a comment is documentation, not a live
        // rule (same tool as the guard, lesson S-068).
        val rules = ResponsiveGuard.stripComments(site)
        assertThat(Regex("""\.header-inner\s*\{[^}]*overflow\s*:\s*hidden""").containsMatchIn(rules))
            .withFailMessage("The baked header clips its absolutely positioned language menu (C-6)")
            .isFalse
        listOf(
            """\.brand-text\s*\{[^}]*display\s*:\s*none""",
            """\.lang-btn\s*\{[^}]*font-size\s*:\s*0\.75rem""",
        ).forEach { reduction ->
            assertThat(Regex(reduction).containsMatchIn(rules))
                .withFailMessage("The baked header lost a mobile reduction — the flex row overflows 320px again (C-5)")
                .isTrue
        }
    }

    @Test
    fun `the baked stylesheet stacks the content panels instead of hiding them`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val site = sourceDir.resolve("assets/css/style.css").readText()

        CONTENT_PANELS.forEach { panel ->
            assertThat(Regex("""$panel\s*\{[^}]*display\s*:\s*none""").containsMatchIn(site))
                .withFailMessage("The baked stylesheet hides $panel instead of stacking it")
                .isFalse
        }

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("hero-panel")
        assertThat(indexHtml).contains("audience-visual")
    }

    @Test
    fun `the baked site aligns the audience pills at every width and the steps on the stacked column`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = ResponsiveGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Responsive violations: ${result.violations}")
            .isTrue

        val maquette = projectDir.resolve("maquette/css/style.css").readText()
        val site = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(site).isEqualTo(maquette)

        assertThat(Regex("""\.audience-pill:nth-child\(even\)\s*\{[^}]*align-self\s*:\s*flex-end""").containsMatchIn(maquette))
            .withFailMessage("The audience pills keep the desktop zig-zag — the pills must share a left edge at every width")
            .isFalse
        assertThat(Regex("""\.steps\s*\{[^}]*grid-template-columns\s*:\s*minmax\(0,\s*1fr\)""").containsMatchIn(maquette))
            .withFailMessage("The mobile steps grid keeps an implicit min-content floor")
            .isTrue
        assertThat(Regex("""\.step\s*\{[^}]*flex-direction\s*:\s*row""").containsMatchIn(maquette))
            .withFailMessage("A step is laid out in a row, putting the body text beside the title")
            .isFalse
    }

    @Test
    fun `the baked header stays pinned at the top of every page after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = FixedHeaderGuard().verifyBaked(tempDir)
        assertThat(result.isSuccess)
            .withFailMessage("Baked fixed-header violations: ${result.violations}")
            .isTrue

        val site = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(site).contains(".site-header")
        assertThat(Regex("""\.site-header\s*\{[^}]*position\s*:\s*fixed""").containsMatchIn(site))
            .withFailMessage("The baked stylesheet no longer pins the header with position: fixed")
            .isTrue
        assertThat(Regex("""\.site-header\s*\{[^}]*position\s*:\s*sticky""").containsMatchIn(site))
            .withFailMessage("The baked stylesheet fell back to position: sticky, confined by the fragment wrapper")
            .isFalse
        assertThat(Regex("""body\s*\{[^}]*padding-top\s*:\s*var\(\s*--navbar-height\s*\)""").containsMatchIn(site))
            .withFailMessage("The baked body no longer reserves the fixed header height")
            .isTrue

        listOf("index.html", "catalogue.html", "details.html", "panier.html", "suivi.html", "confirmation.html", "support.html")
            .forEach { page ->
                val html = tempDir.resolve(page).readText()
                assertThat(html)
                    .withFailMessage("The baked $page lost the #site-header mount the injected nav needs")
                    .contains("id=\"site-header\"")
            }
    }

    @Test
    fun `the baked brand hands the site name back to the nav on scroll after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = BrandScrollGuard().verifyBaked(tempDir)
        assertThat(result.isSuccess)
            .withFailMessage("Baked brand scroll violations: ${result.violations}")
            .isTrue

        val site = sourceDir.resolve("assets/css/style.css").readText()
        assertThat(Regex("""body:has\(\.brand-hero\)\s+\.brand-text\s*\{[^}]*opacity\s*:\s*0""").containsMatchIn(site))
            .withFailMessage("The baked stylesheet no longer hides the nav brand name at the top, scoped to the home")
            .isTrue
        assertThat(Regex("""(?:^|[},])\s*\.brand-text\s*\{[^}]*opacity\s*:\s*0""").containsMatchIn(site))
            .withFailMessage("The baked stylesheet hides the brand name on every page (catalogue, panier, suivi…)")
            .isFalse
        assertThat(site).contains("""html[dir="rtl"] .brand""")

        val nav = sourceDir.resolve("assets/js/nav.js").readText()
        assertThat(nav).contains("BrandVisibilityManager")
        assertThat(nav).doesNotContain("NavTitleSwapper")
        assertThat(nav).contains(".brand-text")

        val indexHtml = tempDir.resolve("index.html").readText()
        assertThat(indexHtml).contains("brand-hero")
        assertThat(indexHtml).contains("talaria.school")

        // EPIC T-BRAND — the nav brand shows the real logo image (shared header.js),
        // the logo asset is baked, the head carries the apple-touch + OpenGraph tags,
        // and the draft proposal folder is excluded from the site (JBake ignore).
        assertThat(sourceDir.resolve("assets/js/header.js").readText())
            .withFailMessage("The shared header.js no longer renders the brand logo image")
            .contains("<img class=\"brand-mark\" src=\"${'$'}{SCRIPT_BASE}../img/logo.png\"")
        assertThat(tempDir.resolve("img/logo.png"))
            .withFailMessage("The baked site is missing the brand logo asset")
            .exists()
        assertThat(tempDir.resolve("img/favicon-32.png")).exists()
        assertThat(tempDir.resolve("img/apple-touch-icon.png")).exists()
        assertThat(tempDir.resolve("img/og-image.png")).exists()
        assertThat(indexHtml).contains("apple-touch-icon")
        assertThat(indexHtml).contains("og:image")
        assertThat(sourceDir.resolve("assets/img/draft"))
            .withFailMessage("The retired draft folder must stay out of the site source (S-078)")
            .doesNotExist()
        assertThat(tempDir.resolve("img/draft"))
            .withFailMessage("The draft folder leaked into the baked site")
            .doesNotExist()
        // EPIC T-BRAND-FAVICON2 — the favicon assets are derived from the vectorised
        // winged-sandal source and shipped through the same bake.
        assertThat(tempDir.resolve("img/favicon.svg"))
            .withFailMessage("The baked site is missing the SVG favicon")
            .exists()
        val favicon = FaviconGuard().verify(projectDir)
        assertThat(favicon.isSuccess)
            .withFailMessage("Favicon source violations: ${favicon.violations}")
            .isTrue
        val faviconBaked = FaviconGuard().verifyBaked(tempDir)
        assertThat(faviconBaked.isSuccess)
            .withFailMessage("Baked favicon violations: ${faviconBaked.violations}")
            .isTrue
    }

    @Test
    fun `the bake never publishes the brand derivation workshop`() {
        assertThat(sourceDir).exists()

        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        // T-BRAND US-1' (S-082) — C-3: before this US the raw derivation sources
        // (`logo2/` vector originals + the `talaria_logo*.png` exports) were copied
        // verbatim by JBake and served publicly with a third-party C2PA manifest.
        // They now live under `jbake/assets/img/logo2/`, excluded by its own
        // `.jbakeignore` (JBake's folder-scoped `directoryOnlyIfNotIgnored`).
        assertThat(sourceDir.resolve("assets/img/logo2/.jbakeignore"))
            .withFailMessage("The derivation workshop must carry its .jbakeignore")
            .exists()
        assertThat(tempDir.resolve("img/logo2"))
            .withFailMessage("The derivation workshop leaked into the baked site")
            .doesNotExist()
        assertThat(tempDir.resolve("img/talaria_logo.png"))
            .withFailMessage("A raw logo export leaked into the baked site")
            .doesNotExist()
        assertThat(tempDir.resolve("img/talaria_logo_simple.png"))
            .withFailMessage("A raw logo export leaked into the baked site")
            .doesNotExist()

        // The obsolete pipeline is gone: no ambiguity about the source of truth.
        assertThat(projectDir.resolve("tools/generate-brand-assets.sh"))
            .withFailMessage("The obsolete brand derivation tool must be removed (US-1')")
            .doesNotExist()

        val guard = FaviconGuard().verify(projectDir)
        assertThat(guard.isSuccess)
            .withFailMessage("Favicon source violations: ${guard.violations}")
            .isTrue
        val baked = FaviconGuard().verifyBaked(tempDir)
        assertThat(baked.isSuccess)
            .withFailMessage("Baked favicon violations: ${baked.violations}")
            .isTrue
    }

    @Test
    fun `the brand book stays the single reference the product honours after the real bake`() {
        assertThat(sourceDir).exists()

        val result = BrandBookGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Brand book violations (the reference drifted from the product): ${result.violations}")
            .isTrue

        // The book is the EAGER reference the project config points at, and it
        // locks the palette to the stylesheet that actually ships.
        assertThat(projectDir.resolve(PosSiteData.posSpec().brand.brandBook)).exists()
        assertThat(projectDir.resolve(PosSiteData.posSpec().brand.agentFile).readText())
            .contains(PosSiteData.posSpec().brand.brandBook)
        assertThat(projectDir.resolve(PosSiteData.posSpec().brand.stylesheet).readText())
            .contains("--navy-dark")
        assertThat(projectDir.resolve(PosSiteData.posSpec().brand.derivationTool)).exists()
        assertThat(projectDir.resolve(PosSiteData.posSpec().brand.sourceAsset)).exists()
    }

    @Test
    fun `the baked site carries the responsive foundations after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        listOf("index.html", "catalogue.html", "details.html", "panier.html", "suivi.html", "confirmation.html", "support.html")
            .forEach { page ->
                val html = tempDir.resolve(page).readText()
                assertThat(html)
                    .withFailMessage("The baked $page lost the responsive viewport meta")
                    .contains("""name="viewport"""")
                assertThat(html)
                    .withFailMessage("The baked $page no longer loads the mobile disclosure module")
                    .contains("js/header.js")
            }

        val maquette = MaquetteDesignSystemGuard().verify(projectDir)
        assertThat(maquette.isSuccess)
            .withFailMessage("Prototype design system violations: ${maquette.violations}")
            .isTrue

        val site = JbakeDesignSystemGuard().verify(projectDir)
        assertThat(site.isSuccess)
            .withFailMessage("Site design system violations: ${site.violations}")
            .isTrue
    }

    @Test
    fun `the editorial pages carry the shared design system after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val blog = tempDir.resolve("blog.html").readText()
        assertThat(blog).contains("post-header")

        val contact = tempDir.resolve("contact.html").readText()
        assertThat(contact).contains("contact-form-card")
        assertThat(contact).contains("toast")

        val site = JbakeDesignSystemGuard().verify(projectDir)
        assertThat(site.isSuccess)
            .withFailMessage("Site design system violations: ${site.violations}")
            .isTrue
    }

    @Test
    fun `the contact forms carry the hardened plumbing after the real bake`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val result = ContactFormGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Contact form violations: ${result.violations}")
            .isTrue

        val bakedContact = tempDir.resolve("contact.html").readText()
        assertThat(bakedContact).contains("""id="contact-success-message"""")
        assertThat(bakedContact).contains("""class="toast show"""")
    }

    @Test
    fun `the Firestore backend contract holds after the real bake`() {
        assertThat(sourceDir).exists()

        val result = FirestoreContractGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firestore contract violations: ${result.violations}")
            .isTrue

        val rules = projectDir.resolve(FirestoreContractGuard.RULES_FILE).readText()
        assertThat(FirestoreContractGuard.declaredCollections(rules))
            .contains(FirestoreContractGuard.ORDERS, FirestoreContractGuard.CONTACT_MESSAGES)

        val ordersBlock = FirestoreContractGuard.ruleBlock(rules, FirestoreContractGuard.ORDERS).orEmpty()
        assertThat(ordersBlock).contains("allow list: if false;")
        assertThat(ordersBlock).doesNotContain("allow read")
        assertThat(ordersBlock).contains("allow get: if true;")

        val orderStore = projectDir.resolve("maquette/js/firebase-order-store.js").readText()
        assertThat(FirestoreContractGuard.clientCollections(orderStore))
            .contains(FirestoreContractGuard.ORDERS)
    }

    @Test
    fun `the order adapter obeys the hardened Firestore rules after the real bake`() {
        assertThat(sourceDir).exists()

        val result = FirebaseOrderStoreGuard().verify(projectDir)
        assertThat(result.isSuccess)
            .withFailMessage("Firebase order store violations: ${result.missing}")
            .isTrue

        // US-6b — the adapter reads a single order by id and never issues the
        // operations the hardened rules deny (no client write, no listing).
        val adapter = projectDir.resolve("maquette/js/firebase-order-store.js").readText()
        assertThat(adapter).contains("firestore.getDoc(")
        assertThat(Regex("""firestore\s*\.\s*(?:setDoc|addDoc)\s*\(""").containsMatchIn(adapter)).isFalse
        assertThat(Regex("""firestore\s*\.\s*(?:getDocs|query|where)\s*\(""").containsMatchIn(adapter)).isFalse
        assertThat(adapter).contains("fallback")

        // The rules the adapter obeys: get allowed, list and write denied.
        val rules = projectDir.resolve(FirestoreContractGuard.RULES_FILE).readText()
        val ordersBlock = FirestoreContractGuard.ruleBlock(rules, FirestoreContractGuard.ORDERS).orEmpty()
        assertThat(ordersBlock).contains("allow get: if true;")
        assertThat(ordersBlock).contains("allow list: if false;")
        assertThat(ordersBlock).contains("allow write: if false;")

        // db.js injects the local backend as the fallback for the denied ops.
        val db = projectDir.resolve("maquette/js/db.js").readText()
        assertThat(db).contains("fallback: createLocalOrderBackend(")
    }

    @Test
    fun `the publication target keeps the canonical domain and stays exclusive`() {
        assertThat(sourceDir).exists()

        val result = PublicationTargetGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Publication target violations: ${result.violations}")
            .isTrue

        val example = projectDir.resolve(PublicationTargetGuard.EXAMPLE_FILE).readText()
        assertThat(PublicationTargetGuard.cnameOf(example))
            .isEqualTo(PublicationTargetGuard.hostOf(projectDir.resolve(PublicationTargetGuard.JBAKE_PROPERTIES)))
    }

    @Test
    fun `the checkout Cloud Function is the server-side price authority`() {
        assertThat(sourceDir).exists()

        val result = CheckoutFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Checkout function violations: ${result.violations}")
            .isTrue

        val catalog = projectDir.resolve(CheckoutFunctionGuard.CATALOG_MODULE).readText()
        CheckoutFunctionGuard.FUNCTION_SURFACE.forEach { member ->
            assertThat(catalog)
                .withFailMessage("The canonical catalogue does not expose $member")
                .contains(member)
        }

        val entry = projectDir.resolve(CheckoutFunctionGuard.ENTRY_POINT).readText()
        assertThat(entry).contains("'${FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE}'")
        assertThat(entry).contains("'${FirestoreContractGuard.ORDERS}'")

        val firebaseJson = projectDir.resolve(CheckoutFunctionGuard.FIREBASE_JSON).readText()
        assertThat(firebaseJson).contains(CheckoutFunctionGuard.FUNCTIONS_SOURCE)
        assertThat(firebaseJson).contains(CheckoutFunctionGuard.RUNTIME)
    }

    @Test
    fun `the suivi Cloud Function tracks orders through the committed function`() {
        assertThat(sourceDir).exists()

        val result = TrackFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Track function violations: ${result.violations}")
            .isTrue

        val track = projectDir.resolve(TrackFunctionGuard.TRACK_MODULE).readText()
        TrackFunctionGuard.TRACK_SURFACE.forEach { member ->
            assertThat(track)
                .withFailMessage("The tracking module does not expose $member")
                .contains(member)
        }

        val entry = projectDir.resolve(TrackFunctionGuard.ENTRY_POINT).readText()
        assertThat(entry).contains("'${TrackFunctionGuard.SUIVI_CALLABLE}'")
        assertThat(entry).contains("'${FirestoreContractGuard.ORDERS}'")
    }

    @Test
    fun `the onContactMessage Cloud Function notifies the site through the committed function`() {
        assertThat(sourceDir).exists()

        val result = ContactFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Contact function violations: ${result.violations}")
            .isTrue

        val builder = projectDir.resolve(ContactFunctionGuard.BUILDER_MODULE).readText()
        ContactFunctionGuard.BUILDER_SURFACE.forEach { member ->
            assertThat(builder)
                .withFailMessage("The notification builder does not expose $member")
                .contains(member)
        }

        val entry = projectDir.resolve(ContactFunctionGuard.ENTRY_POINT).readText()
        assertThat(entry).contains(ContactFunctionGuard.CONTACT_TRIGGER)
        assertThat(entry).contains("'${FirestoreContractGuard.CONTACT_MESSAGES}/{docId}'")

        val manifest = projectDir.resolve(ContactFunctionGuard.PACKAGE_JSON).readText()
        assertThat(manifest).contains(ContactFunctionGuard.MAIL_DEPENDENCY)
    }

    @Test
    fun `the validate workflow is explicit-only and runs the full suite`() {
        assertThat(sourceDir).exists()

        val result = CiContractGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("The validate workflow must be manual-only and still run the full suite: ${result.violations}")
            .isTrue
    }

    @Test
    fun `the deploy workflow detects a foreign site served at the canonical domain`() {
        assertThat(sourceDir).exists()

        val result = PostDeploySmokeGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("The deploy workflow would not detect a clobbered site (T-DEPLOY-404 US-3): ${result.violations}")
            .isTrue

        // The smoke must reach the committed canonical host, assert the served
        // content, and fail the run — the exact three conditions the guard locks.
        val workflow =
            projectDir.parentFile.parentFile
                .resolve(PosSiteData.posSpec().workflows.deploy)
                .readText()
        val canonicalHost =
            PostDeploySmokeGuard.cnameOf(
                projectDir.resolve(PostDeploySmokeGuard.EXAMPLE_FILE).readText(),
            )
        assertThat(canonicalHost).isEqualTo("talaria.school")
        assertThat(workflow).contains("curl")
        assertThat(workflow).contains(canonicalHost)
        assertThat(workflow).contains("""id="site-header"""")
        assertThat(workflow).contains("exit 1")
    }

    @Test
    fun `baked article and editorial pages expose their localized chrome`() {
        val oven = Oven(sourceDir, tempDir, false)
        oven.bake()
        assertThat(oven.errors).isEmpty()

        val archive = tempDir.resolve("archive.html").readText()
        assertThat(archive).contains("""data-i18n="archive.title"""")

        val blog = tempDir.resolve("blog.html").readText()
        assertThat(blog).contains("""data-i18n="blog.archiveLink"""")
        assertThat(blog).contains("""data-i18n="blog.archiveLabel"""")
        assertThat(blog).contains("""data-i18n="blog.recentTitle"""")

        val details = tempDir.resolve("details.html").readText()
        assertThat(details).contains("""data-i18n="formation.select"""")
        assertThat(details).contains("""data-i18n="formation.subtotal"""")
        assertThat(details).contains("""data-i18n="formation.countModules"""")
        assertThat(details).contains("""data-i18n="formation.bloc"""")
        assertThat(details).contains("""data-i18n="formation.viewCart"""")

        val panier = tempDir.resolve("panier.html").readText()
        assertThat(panier).contains("""data-i18n-ph="panier.fullName"""")
    }

    private companion object {
        private val CONTENT_PANELS = listOf(".hero-panel", ".audience-visual")
    }
}
