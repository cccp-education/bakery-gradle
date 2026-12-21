package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class MaquetteParityGuardTest {
    @Test
    fun `verify passes when the maquette mirrors the jbake source`() {
        val result = MaquetteParityGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Parity violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a shared module that drifted from the jbake asset`() {
        val project = baseProject()
        File(project, "maquette/js/cart.js").writeText("drifted")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.DRIFTED_MODULE, "js/cart.js"),
        )
    }

    @Test
    fun `verify reports a migrated plumbing module missing from the maquette`() {
        val project = baseProject()
        File(project, "maquette/js/phone-format.js").delete()

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_MODULE, "js/phone-format.js"),
        )
    }

    @Test
    fun `verify reports a firebase module that drifted from the jbake asset`() {
        val project = baseProject()
        File(project, "maquette/js/firebase-app.js").writeText("drifted")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.DRIFTED_MODULE, "js/firebase-app.js"),
        )
    }

    @Test
    fun `verify reports a module added to jbake but never ported to the maquette`() {
        val project = baseProject()
        File(project, "jbake/assets/js/brand-new-feature.js").writeText("// a future module")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_MODULE, "js/brand-new-feature.js"),
        )
    }

    @Test
    fun `verify reports an image added to jbake but never ported to the maquette`() {
        val project = baseProject()
        File(project, "jbake/assets/img/brand-new-banner.png").writeText("png")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_IMAGE, "img/brand-new-banner.png"),
        )
    }

    @Test
    fun `verify reports an image whose bytes drifted from the jbake asset`() {
        val project = baseProject()
        File(project, "maquette/img/logo.png").writeText("drifted")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.DRIFTED_IMAGE, "img/logo.png"),
        )
    }

    @Test
    fun `verify keeps the documented raw brand sources out of the image inventory`() {
        val project = baseProject()
        // T-BRAND US-1' (S-082) — all raw sources now live under `logo2/`, which the
        // bake excludes with its own `.jbakeignore`. The inventory must still skip
        // them (the legacy bare-name exemption stays for safety).
        File(project, "jbake/assets/img/logo2/talaria_logo.png")
            .also { it.parentFile.mkdirs() }
            .writeText("raw")
        File(project, "jbake/assets/img/talaria_logo.png").writeText("raw")
        File(project, "jbake/assets/img/logo2/talaria_sandale_marine.svg").writeText("<svg/>")
        File(project, "jbake/assets/img/logo2/.jbakeignore").writeText("")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("Raw brand sources leaked into the image inventory: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a mirrored page missing the firebase bootstrap wiring`() {
        val project = baseProject()
        File(project, "maquette/index.html").writeText(page(keys = listOf("hero.title"), firebase = false))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_FIREBASE_WIRING, "index.html"),
        )
    }

    @Test
    fun `verify reports a committed project identity leaked into the maquette`() {
        val project = baseProject()
        File(project, "maquette/js/firebase-config.js")
            .writeText("var apiKey = 'AIzaSyLeakedKey0000000000000000000000000';")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.LEAKED_SECRET, "js/firebase-config.js → AIza"),
        )
    }

    @Test
    fun `verify reports a page missing an i18n key carried by the jbake template`() {
        val project = baseProject()
        File(project, "maquette/catalogue.html")
            .writeText(page(keys = listOf("formations.other")))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_I18N_KEY, "catalogue.html → formations.title"),
        )
    }

    @Test
    fun `verify reports a page without the main-content landmark`() {
        val project = baseProject()
        File(project, "maquette/index.html").writeText(page(keys = listOf("hero.title"), landmark = false))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_LANDMARK, "index.html"),
        )
    }

    @Test
    fun `verify reports a page without the skip-link anchor`() {
        val project = baseProject()
        File(project, "maquette/details.html").writeText(page(keys = listOf("formation.objectifs"), skipLink = false))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_SKIP_LINK, "details.html"),
        )
    }

    @Test
    fun `verify reports the missing skip-link stylesheet rule`() {
        val project = baseProject()
        File(project, "maquette/css/style.css").writeText("body { margin: 0; }")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_SKIP_LINK_STYLE, "css/style.css → .skip-link"),
        )
    }

    @Test
    fun `verify reports the missing contact form on the support page`() {
        val project = baseProject()
        File(project, "maquette/support.html").writeText(page(keys = listOf("support.title")))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_CONTACT_FORM, "support.html"),
        )
    }

    @Test
    fun `verify reports a contact form page that dropped the Turnstile wiring`() {
        val project = baseProject()
        File(project, "maquette/support.html").writeText(
            page(
                keys = listOf("contact.title"),
                extra =
                    """<form id="contact-form"><input name="hp_name" /></form>""" +
                        """<script src="js/contact.js"></script>""",
            ),
        )

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_TURNSTILE_WIRING, "support.html"),
        )
    }

    @Test
    fun `verify reports a phone field page without the dial-code plumbing`() {
        val project = baseProject()
        File(project, "maquette/panier.html").writeText(
            page(keys = listOf("panier.title"), extra = """<input type="tel" id="phone" name="phone" />"""),
        )

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_PHONE_PLUMBING, "panier.html"),
        )
    }

    @Test
    fun `verify reports a page reachable from the shared navigation but absent from the maquette`() {
        val project = baseProject()
        File(project, "maquette/js/header.js").writeText("""<a href="about.html">About</a>""")
        File(project, "jbake/assets/js/header.js").writeText("""<a href="about.html">About</a>""")

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_REACHABLE_PAGE, "about.html"),
        )
    }

    @Test
    fun `verify reports a mirrored page whose markup drifted from the jbake template`() {
        val project = baseProject()
        File(project, "maquette/catalogue.html")
            .writeText(page(keys = listOf("formations.title")).replace("</body>", "<div class=\"legacy-banner\"></div></body>"))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.DRIFTED_PAGE_MARKUP, "catalogue.html"),
        )
    }

    @Test
    fun `verify keeps the editorial jbake pages out of the parity scope`() {
        val project = baseProject()
        File(project, "jbake/templates/about.thyme").writeText(page(keys = listOf("about.chip")))
        File(project, "jbake/templates/contact.thyme").writeText(page(keys = listOf("contact.title")))

        val result = MaquetteParityGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("Editorial pages leaked into parity scope: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports the missing maquette directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-maquette-${System.nanoTime()}")

        val result = MaquetteParityGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteParityViolation(MaquetteParityGuard.MISSING_DIRECTORY, MaquetteParityGuard.MISSING_DIRECTORY),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria maquette`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = MaquetteParityGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Maquette parity violations: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    private fun page(
        keys: List<String>,
        landmark: Boolean = true,
        skipLink: Boolean = true,
        firebase: Boolean = true,
        extra: String = "",
    ): String {
        val attrs = keys.joinToString("") { """data-i18n="$it" """ }
        val main = if (landmark) """id="main-content"""" else ""
        val skip = if (skipLink) """<a class="skip-link" href="#main-content">skip</a>""" else ""
        val wiring = if (firebase) FIREBASE_SCRIPTS else ""
        return "<html><body>$skip<main $main $attrs>$extra</main>$wiring</body></html>"
    }

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-maquette-test-${System.nanoTime()}")

        val pages =
            mapOf(
                "index" to "hero.title",
                "catalogue" to "formations.title",
                "details" to "formation.objectifs",
                "panier" to "panier.title",
                "suivi" to "suivi.title",
                "confirmation" to "confirmation.title",
                "acces" to "acces.title",
            )
        pages.forEach { (name, key) ->
            File(dir, "maquette/$name.html")
                .also { it.parentFile.mkdirs() }
                .writeText(page(keys = listOf(key)))
            File(dir, "jbake/templates/$name.thyme")
                .also { it.parentFile.mkdirs() }
                .writeText(page(keys = listOf(key)))
        }

        val supportExtra =
            """<form id="contact-form"><input name="hp_name" /></form>""" +
                """<script src="js/contact.js"></script>""" +
                """<script src="js/phone-format.js"></script>""" +
                """<script src="js/phone-input.js"></script>""" +
                """<input type="tel" id="phone" name="phone" />""" +
                TURNSTILE_SCRIPTS
        File(dir, "maquette/support.html").writeText(
            page(keys = listOf("contact.title"), extra = supportExtra),
        )
        File(dir, "jbake/templates/support.thyme").writeText(
            page(keys = listOf("contact.title"), extra = supportExtra),
        )

        val panierExtra =
            """<script src="js/phone-format.js"></script>""" +
                """<script src="js/phone-input.js"></script>""" +
                """<input type="tel" id="phone" name="phone" />"""
        File(dir, "maquette/panier.html").writeText(
            page(keys = listOf("panier.title"), extra = panierExtra),
        )
        File(dir, "jbake/templates/panier.thyme").writeText(
            page(keys = listOf("panier.title"), extra = panierExtra),
        )

        val moduleNames = MaquetteParityGuard.SHARED_MODULES + MaquetteParityGuard.REQUIRED_MODULES
        moduleNames.forEach { module ->
            val body = "// $module"
            File(dir, "maquette/js/$module").also { it.parentFile.mkdirs() }.writeText(body)
            File(dir, "jbake/assets/js/$module").also { it.parentFile.mkdirs() }.writeText(body)
        }

        // The published images the prototype mirrors byte-identically, plus the
        // documented raw brand sources that live only in the site tree (out of the
        // inventory scope).
        val images =
            listOf(
                "logo.png",
                "favicon.svg",
                "favicon-32.png",
                "og-image.png",
                "apple-touch-icon.png",
            )
        images.forEach { image ->
            File(dir, "maquette/img/$image").also { it.parentFile.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
            File(dir, "jbake/assets/img/$image").also { it.parentFile.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
        }
        File(dir, "jbake/assets/img/logo2/talaria_logo.png")
            .also { it.parentFile.mkdirs() }
            .writeBytes(byteArrayOf(9))
        File(dir, "jbake/assets/img/logo2/talaria_sandale_marine.svg").writeText("<svg/>")
        File(dir, "jbake/assets/img/logo2/.jbakeignore").writeText("")

        File(dir, "maquette/css/style.css")
            .also { it.parentFile.mkdirs() }
            .writeText(".skip-link { position: absolute; }")

        return dir
    }

    private companion object {
        private val FIREBASE_SCRIPTS =
            """<script src="js/firebase-config.local.js"></script>""" +
                """<script src="js/firebase-config.js"></script>""" +
                """<script src="js/firebase-app.js"></script>"""

        private val TURNSTILE_SCRIPTS =
            """<script src="js/turnstile-config.local.js"></script>""" +
                """<script src="js/turnstile.js"></script>"""
    }
}
