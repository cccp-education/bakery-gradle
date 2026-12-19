package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class BrandScrollGuardTest {
    @Test
    fun `verify passes when the nav swaps the brand icon for its name on scroll`() {
        val result = BrandScrollGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Brand scroll violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports the bugged NavTitleSwapper still driving the brand`() {
        val project = baseProject()
        File(project, "maquette/js/nav.js")
            .appendText("\n// NavTitleSwapper\n")

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.BRAND_SWAPPER_STILL_PRESENT,
                "js/nav.js → NavTitleSwapper",
            ),
        )
    }

    @Test
    fun `verify reports the missing BrandVisibilityManager port`() {
        val project = baseProject()
        File(project, "maquette/js/nav.js")
            .writeText(NAV_JS.replace("BrandVisibilityManager", "LegacyBrandSwap"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_BRAND_VISIBILITY,
                "js/nav.js → BrandVisibilityManager",
            ),
        )
    }

    @Test
    fun `verify reports the missing brand-text selector in the nav module`() {
        val project = baseProject()
        File(project, "maquette/js/nav.js")
            .writeText(NAV_JS.replace(".brand-text", ".brand-label"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_BRAND_TEXT_SELECTOR,
                "js/nav.js → .brand-text",
            ),
        )
    }

    @Test
    fun `verify reports the missing nav module`() {
        val project = baseProject()
        File(project, "maquette/js/nav.js").delete()

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_NAV_MODULE, "js/nav.js"),
        )
    }

    @Test
    fun `verify reports a brand text visible at the top of the page`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("opacity: 0;", "opacity: 1;"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_HIDDEN_BRAND_TEXT,
                "maquette/css/style.css → body:has(.brand-hero) .brand-text { opacity: 0 }",
            ),
        )
    }

    @Test
    fun `verify reports a brand text hidden for every page instead of the home`() {
        val project = baseProject()
        // The pilot bug: a bare `.brand-text { opacity: 0 }` leaks to catalogue,
        // panier, suivi… where no brand hero exists, so the name never shows.
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("body:has(.brand-hero) .brand-text", ".brand-text"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.GLOBAL_HIDDEN_BRAND_TEXT,
                "maquette/css/style.css → .brand-text { opacity: 0 } (must be scoped to body:has(.brand-hero))",
            ),
        )
    }

    @Test
    fun `verify reports a missing RTL brand rule`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("""html[dir="rtl"] .brand { flex-direction: row-reverse; }""", ""))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_RTL_BRAND,
                """maquette/css/style.css → html[dir="rtl"] .brand""",
            ),
        )
    }

    @Test
    fun `verify reports a missing dedicated brand hero on the home`() {
        val project = baseProject()
        File(project, "maquette/index.html")
            .writeText(PAGE.replace("brand-hero", "hero-slogan"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_BRAND_HERO, "maquette/index.html"),
        )
    }

    @Test
    fun `verify reports a missing dedicated brand hero on the home template`() {
        val project = baseProject()
        File(project, "jbake/templates/index.thyme")
            .writeText(TEMPLATE.replace("brand-hero", "hero-slogan"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_BRAND_HERO, "jbake/templates/index.thyme"),
        )
    }

    @Test
    fun `verify reports the missing maquette directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-brand-${System.nanoTime()}")

        val result = BrandScrollGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_DIRECTORY, BrandScrollGuard.MISSING_DIRECTORY),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria maquette`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = BrandScrollGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Brand scroll violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verifyBaked passes when the baked nav carries the brand visibility manager`() {
        val result = BrandScrollGuard().verifyBaked(bakedOutput())

        assertThat(result.isSuccess)
            .withFailMessage("Baked brand scroll violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verifyBaked reports a baked stylesheet that shows the brand text at the top`() {
        val output = bakedOutput()
        File(output, "css/style.css").writeText(CSS.replace("opacity: 0;", "opacity: 1;"))

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.BAKED_BRAND_TEXT_NOT_HIDDEN,
                "css/style.css → body:has(.brand-hero) .brand-text { opacity: 0 }",
            ),
        )
    }

    @Test
    fun `verifyBaked reports a baked stylesheet that hides the brand text on every page`() {
        val output = bakedOutput()
        File(output, "css/style.css")
            .writeText(CSS.replace("body:has(.brand-hero) .brand-text", ".brand-text"))

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.GLOBAL_HIDDEN_BRAND_TEXT,
                "css/style.css → .brand-text { opacity: 0 } (must be scoped to body:has(.brand-hero))",
            ),
        )
    }

    @Test
    fun `verifyBaked reports a baked nav module without the port`() {
        val output = bakedOutput()
        File(output, "js/nav.js").writeText(NAV_JS.replace("BrandVisibilityManager", "LegacyBrandSwap"))

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.BAKED_BRAND_VISIBILITY_MISSING,
                "js/nav.js → BrandVisibilityManager",
            ),
        )
    }

    @Test
    fun `verifyBaked reports a baked home that lost the dedicated brand hero`() {
        val output = bakedOutput()
        File(output, "index.html").writeText(PAGE.replace("brand-hero", "hero-slogan"))

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.BAKED_BRAND_HERO_MISSING, "index.html"),
        )
    }

    @Test
    fun `verifyBaked reports the missing baked output directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-baked-brand-${System.nanoTime()}")

        val result = BrandScrollGuard().verifyBaked(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_DIRECTORY, BrandScrollGuard.MISSING_DIRECTORY),
        )
    }

    @Test
    fun `verify reports a brand still rendering the TS text pastille instead of the logo`() {
        val project = baseProject()
        File(project, "maquette/js/header.js")
            .writeText(HEADER_JS.replace(BRAND_MARK_IMG, "<span class=\"brand-mark\">TS</span>"))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_BRAND_LOGO_REF,
                "js/header.js → $BRAND_MARK_IMG",
            ),
        )
        assertThat(result.violations.map { it.kind })
            .contains(BrandScrollGuard.BRAND_TS_PASTILLE_STILL_PRESENT)
    }

    @Test
    fun `verify reports a brand logo not styled as an image`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("object-fit: contain;", ""))

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.MISSING_BRAND_LOGO_STYLE,
                "maquette/css/style.css → object-fit: contain",
            ),
        )
    }

    @Test
    fun `verify reports a missing brand logo asset`() {
        val project = baseProject()
        File(project, "maquette/img/logo.png").delete()

        val result = BrandScrollGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_BRAND_LOGO, "img/logo.png"),
        )
    }

    @Test
    fun `verifyBaked reports a baked site missing the brand logo asset`() {
        val output = bakedOutput()
        File(output, "img/logo.png").delete()

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(BrandScrollGuard.MISSING_BRAND_LOGO, "img/logo.png"),
        )
    }

    @Test
    fun `verifyBaked reports a baked head without apple-touch nor og image`() {
        val output = bakedOutput()
        File(output, "index.html").writeText(PAGE.replace("apple-touch-icon", "touch").replace("og:image", "og"))

        val result = BrandScrollGuard().verifyBaked(output)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            BrandScrollViolation(
                BrandScrollGuard.BAKED_BRAND_HEAD_MISSING,
                "index.html → apple-touch-icon + og:image",
            ),
        )
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-brand-${System.nanoTime()}")
        File(dir, "maquette/js/nav.js").also { it.parentFile.mkdirs() }.writeText(NAV_JS)
        File(dir, "maquette/js/header.js").writeText(HEADER_JS)
        File(dir, "maquette/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "maquette/index.html").writeText(PAGE)
        File(dir, "maquette/img/logo.png").also { it.parentFile.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
        File(dir, "jbake/templates/index.thyme").also { it.parentFile.mkdirs() }.writeText(TEMPLATE)
        return dir
    }

    private fun bakedOutput(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-brand-baked-${System.nanoTime()}")
        File(dir, "css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "js/nav.js").also { it.parentFile.mkdirs() }.writeText(NAV_JS)
        File(dir, "index.html").writeText(PAGE)
        File(dir, "catalogue.html").writeText(PAGE.replace("<h2 class=\"brand-hero\">talaria.school</h2>", ""))
        File(dir, "img/logo.png").also { it.parentFile.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
        return dir
    }

    private companion object {
        /** Must match the shared `header.js` brand markup (EPIC T-BRAND). */
        private const val BRAND_MARK_IMG =
            "<img class=\"brand-mark\" src=\"\${SCRIPT_BASE}../img/logo.png\""

        private const val NAV_JS =
            """
            /* BrandVisibilityManager — icon only at the top, name fades in on scroll. */
            (function () {
              function createBrandVisibilityManager(options) {
                var brandText = options.brandText; // navbar .brand-text
                var heroAnchor = options.heroAnchor;
              }
            })();
            """

        private const val HEADER_JS =
            """<a class="brand" href="index.html">""" +
                BRAND_MARK_IMG +
                """ alt="" width="40" height="40"/><span class="brand-text">talaria.school</span></a>"""

        private const val CSS =
            """
            body:has(.brand-hero) .brand-text { opacity: 0; }
            html[dir="rtl"] .brand { flex-direction: row-reverse; }
            .brand-mark { width: 40px; object-fit: contain; }
            """

        private val PAGE =
            """<html><head><link rel="apple-touch-icon" href="img/apple-touch-icon.png"/>""" +
                """<meta property="og:image" content="img/og-image.png"/></head><body>""" +
                """<div id="site-header"></div>""" +
                """<section class="hero"><h2 class="brand-hero">talaria.school</h2></section>""" +
                """<script src="js/nav.js"></script></body></html>"""

        private val TEMPLATE =
            """<section class="hero"><h2 class="brand-hero">talaria.school</h2></section>"""
    }
}
