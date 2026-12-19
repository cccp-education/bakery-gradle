package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class MaquetteDesignSystemGuardTest {
    @Test
    fun `verify passes when the maquette carries the promoted design system`() {
        val result = MaquetteDesignSystemGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing palette token`() {
        val project = baseProject()
        File(project, "maquette/css/style.css").writeText(CSS.replace("--indigo:", "--legacy-indigo:"))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_DESIGN_TOKEN,
                "css/style.css → --indigo",
            ),
        )
    }

    @Test
    fun `verify reports a missing display font`() {
        val project = baseProject()
        File(project, "maquette/css/style.css").writeText(CSS.replace("Sora", "system-ui"))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_DESIGN_TOKEN,
                "css/style.css → Sora",
            ),
        )
    }

    @Test
    fun `verify reports a page that lost a structural marker`() {
        val project = baseProject()
        File(project, "maquette/index.html").writeText(page(markers = listOf("hero-panel")))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_MARKER,
                "index.html → stats-band",
            ),
        )
    }

    @Test
    fun `verify reports a scroll-to-top icon squeezed by the shared button padding`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace("#scrollToTopBtn { padding: 0; }", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_ICON_BUTTON_RESET,
                "css/style.css → #scrollToTopBtn padding reset",
            ),
        )
    }

    @Test
    fun `verify reports a catalogue selector dropped from the shared stylesheet`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".financing-grid { display: grid; }", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "css/style.css → .financing-grid",
            ),
        )
    }

    @Test
    fun `verify reports a support page that lost a structural marker`() {
        val project = baseProject()
        File(project, "maquette/support.html").writeText(page(markers = listOf("support-layout")))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_MARKER,
                "support.html → notes-card",
            ),
        )
    }

    @Test
    fun `verify reports a support selector dropped from the shared stylesheet`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".support-sidebar { display: flex; }", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "css/style.css → .support-sidebar",
            ),
        )
    }

    @Test
    fun `verify reports a tunnel page that lost its shared header`() {
        val project = baseProject()
        File(project, "maquette/details.html").writeText(page(markers = listOf("card-body")))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_MARKER,
                "details.html → tunnel-header",
            ),
        )
    }

    @Test
    fun `verify reports a checkout page that lost its card body`() {
        val project = baseProject()
        File(project, "maquette/panier.html").writeText(page(markers = listOf("tunnel-header")))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_MARKER,
                "panier.html → card-body",
            ),
        )
    }

    @Test
    fun `verify reports a tunnel selector dropped from the shared stylesheet`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".tunnel-header { color: #fff; }", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "css/style.css → .tunnel-header",
            ),
        )
    }

    @Test
    fun `verify reports the missing suivi spacing utility`() {
        val project = baseProject()
        File(project, "maquette/css/style.css")
            .writeText(CSS.replace(".mt-4 { margin-top: 2rem; }", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "css/style.css → .mt-4",
            ),
        )
    }

    @Test
    fun `verify reports the missing maquette stylesheet`() {
        val project = baseProject()
        File(project, "maquette/css/style.css").delete()

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_STYLESHEET,
                "css/style.css",
            ),
        )
    }

    @Test
    fun `verify reports a prototype page that lost the responsive viewport`() {
        val project = baseProject()
        File(project, "maquette/index.html")
            .writeText(page().replace("""<meta name="viewport" content="width=device-width, initial-scale=1.0">""", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_RESPONSIVE_VIEWPORT,
                "index.html",
            ),
        )
    }

    @Test
    fun `verify reports a prototype page that no longer loads the mobile disclosure`() {
        val project = baseProject()
        File(project, "maquette/index.html")
            .writeText(page().replace("""<script src="js/header.js"></script>""", ""))

        val result = MaquetteDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_MOBILE_DISCLOSURE,
                "index.html → js/header.js",
            ),
        )
    }

    @Test
    fun `verify reports the missing maquette directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-design-${System.nanoTime()}")

        val result = MaquetteDesignSystemGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            MaquetteDesignSystemViolation(
                MaquetteDesignSystemGuard.MISSING_DIRECTORY,
                MaquetteDesignSystemGuard.MISSING_DIRECTORY,
            ),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria maquette`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = MaquetteDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    private fun page(markers: List<String> = INDEX_MARKERS): String {
        val body = markers.joinToString("") { """<div class="$it"></div>""" }
        return """
            <html>
            <head><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
            <body>$body<script src="js/header.js"></script></body>
            </html>
            """.trimIndent()
    }

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-design-test-${System.nanoTime()}")

        File(dir, "maquette/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "maquette/index.html").writeText(page())
        File(dir, "maquette/catalogue.html").writeText(page(markers = CATALOGUE_MARKERS))
        File(dir, "maquette/support.html").writeText(page(markers = SUPPORT_MARKERS))
        File(dir, "maquette/panier.html").writeText(page(markers = TUNNEL_MARKERS))
        File(dir, "maquette/details.html").writeText(page(markers = TUNNEL_HEADER_MARKER))
        File(dir, "maquette/suivi.html").writeText(page(markers = SUIVI_MARKERS))
        File(dir, "maquette/confirmation.html").writeText(page(markers = TUNNEL_MARKERS))

        return dir
    }

    private companion object {
        private val INDEX_MARKERS = listOf("hero-panel", "stats-band", "promise-grid", "audience-split")
        private val CATALOGUE_MARKERS = listOf("catalogue-header", "catalogue-tabs", "financing-grid")
        private val SUPPORT_MARKERS = listOf("support-layout", "contact-form-card", "notes-card")
        private val TUNNEL_MARKERS = listOf("tunnel-header", "card-body")
        private val TUNNEL_HEADER_MARKER = listOf("tunnel-header")
        private val SUIVI_MARKERS = listOf("tunnel-header", "card-body")

        private val CSS =
            """
            @import url('https://fonts.googleapis.com/css2?family=Sora:wght@400;600;700;800&display=swap');

            :root {
              --indigo:     #4f46e5;
              --sky:        #0ea5e9;
              --sage:       #4d7c6a;
              --amber-pale: #fef3c7;
              --teal-light: #ccfbf1;
            }

            #scrollToTopBtn { padding: 0; }
            #scrollToTopBtn svg { display: block; }

            .catalogue-header { color: #fff; }
            .catalogue-tabs { display: flex; }
            .tab-btn { border-radius: 999px; }
            .catalogue-card { display: flex; }
            .level-badge { border-radius: 6px; }
            .financing-grid { display: grid; }
            .financing-card { padding: 1.5rem; }

            .support-header { color: #fff; }
            .support-layout { display: grid; }
            .contact-form-card { overflow: hidden; }
            .contact-form-header { padding: 1.4rem 1.8rem; }
            .contact-form-body { padding: 1.8rem; }
            .support-sidebar { display: flex; }
            .notes-card { overflow: hidden; }
            .notes-card-header { padding: 1rem 1.3rem; }
            .notes-card-body { padding: 1rem 1.3rem; }

            .tunnel-header { color: #fff; }
            .card-body { padding: 1.6rem; }
            .mt-4 { margin-top: 2rem; }

            .skip-link { position: absolute; }
            """.trimIndent()
    }
}
