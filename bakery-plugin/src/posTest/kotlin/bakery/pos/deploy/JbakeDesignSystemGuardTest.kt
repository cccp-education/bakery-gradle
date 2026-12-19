package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class JbakeDesignSystemGuardTest {
    @Test
    fun `verify passes when the site carries the adopted design system`() {
        val result = JbakeDesignSystemGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a site stylesheet that drifted from the prototype source`() {
        val project = baseProject()
        File(project, "jbake/assets/css/style.css").writeText(CSS.replace("padding: 0;", "padding: 4px;"))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.DRIFTED_STYLESHEET,
                "assets/css/style.css → maquette/css/style.css",
            ),
        )
    }

    @Test
    fun `verify reports a missing palette token`() {
        val project = baseProject()
        val drifted = CSS.replace("--indigo:", "--legacy-indigo:")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_DESIGN_TOKEN,
                "assets/css/style.css → --indigo",
            ),
        )
    }

    @Test
    fun `verify reports a missing brand text compatibility selector`() {
        val project = baseProject()
        val drifted = CSS.replace("body:has(.brand-hero) .brand-text { opacity: 0; }", "")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_COMPAT_SELECTOR,
                "assets/css/style.css → .brand-text",
            ),
        )
    }

    @Test
    fun `verify reports a template that lost a structural marker`() {
        val project = baseProject()
        File(project, "jbake/templates/index.thyme").writeText(page(markers = listOf("hero-panel")))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/index.thyme → stats-band",
            ),
        )
    }

    @Test
    fun `verify reports a catalogue template that lost a structural marker`() {
        val project = baseProject()
        File(project, "jbake/templates/catalogue.thyme").writeText(page(markers = listOf("catalogue-tabs")))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/catalogue.thyme → catalogue-header",
            ),
        )
    }

    @Test
    fun `verify reports a catalogue selector dropped from the shared stylesheet`() {
        val project = baseProject()
        val drifted = CSS.replace(".financing-grid { display: grid; }", "")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "assets/css/style.css → .financing-grid",
            ),
        )
    }

    @Test
    fun `verify reports a support template that lost a structural marker`() {
        val project = baseProject()
        File(project, "jbake/templates/support.thyme").writeText(page(markers = listOf("support-layout")))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/support.thyme → contact-form-card",
            ),
        )
    }

    @Test
    fun `verify reports a support selector dropped from the shared stylesheet`() {
        val project = baseProject()
        val drifted = CSS.replace(".support-sidebar { display: flex; }", "")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "assets/css/style.css → .support-sidebar",
            ),
        )
    }

    @Test
    fun `verify reports a tunnel template that lost a structural marker`() {
        val project = baseProject()
        File(project, "jbake/templates/panier.thyme").writeText(page(markers = listOf("tunnel-header")))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/panier.thyme → card-body",
            ),
        )
    }

    @Test
    fun `verify reports a tunnel page that lost its shared header`() {
        val project = baseProject()
        File(project, "jbake/templates/details.thyme").writeText(page(markers = listOf("card-body")))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/details.thyme → tunnel-header",
            ),
        )
    }

    @Test
    fun `verify reports a tunnel selector dropped from the shared stylesheet`() {
        val project = baseProject()
        val drifted = CSS.replace(".tunnel-header { color: #fff; }", "")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "assets/css/style.css → .tunnel-header",
            ),
        )
    }

    @Test
    fun `verify reports the missing suivi spacing utility`() {
        val project = baseProject()
        val drifted = CSS.replace(".mt-4 { margin-top: 2rem; }", "")
        File(project, "maquette/css/style.css").writeText(drifted)
        File(project, "jbake/assets/css/style.css").writeText(drifted)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_SELECTOR,
                "assets/css/style.css → .mt-4",
            ),
        )
    }

    @Test
    fun `verify reports the missing site stylesheet`() {
        val project = baseProject()
        File(project, "jbake/assets/css/style.css").delete()

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_STYLESHEET,
                "assets/css/style.css",
            ),
        )
    }

    @Test
    fun `verify reports a site head fragment that lost the responsive viewport`() {
        val project = baseProject()
        File(project, "jbake/templates/header.thyme")
            .writeText("""<head th:fragment="head"><meta charset="UTF-8"/></head>""")

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_RESPONSIVE_VIEWPORT,
                "templates/header.thyme",
            ),
        )
    }

    @Test
    fun `verify reports a page template that no longer mounts the mobile disclosure`() {
        val project = baseProject()
        val page =
            File(project, "jbake/templates/index.thyme")
                .readText()
                .replace("""<div th:replace="menu.thyme::menu"/>""", "")
                .replace("""<div th:replace="footer.thyme::footer"/>""", "")
        File(project, "jbake/templates/index.thyme").writeText(page)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_MOBILE_DISCLOSURE_MOUNT,
                "templates/index.thyme → menu.thyme::menu",
            ),
        )
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_MOBILE_DISCLOSURE_MOUNT,
                "templates/index.thyme → footer.thyme::footer",
            ),
        )
    }

    @Test
    fun `verify reports a page template fragmenting the breakpoint scale`() {
        val project = baseProject()
        val page =
            File(project, "jbake/templates/index.thyme")
                .readText()
                .replace(
                    "<body>",
                    """<head><style>@media (max-width: 720px) { .promise-grid { grid-template-columns: 1fr; } }</style></head><body>""",
                )
        File(project, "jbake/templates/index.thyme").writeText(page)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.ORPHAN_TEMPLATE_BREAKPOINT,
                "templates/index.thyme → @media (max-width: 720px)",
            ),
        )
    }

    @Test
    fun `verify reports a template class the design system does not define`() {
        val project = baseProject()
        val page =
            File(project, "jbake/templates/index.thyme")
                .readText()
                .replace("<body>", """<body><span class="text-muted">legacy</span>""")
        File(project, "jbake/templates/index.thyme").writeText(page)

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.UNDEFINED_TEMPLATE_CLASS,
                "templates/index.thyme → text-muted",
            ),
        )
    }

    @Test
    fun `verify reports an editorial template that lost its structural marker`() {
        val project = baseProject()
        File(project, "jbake/templates/blog.thyme").writeText(page(markers = emptyList()))

        val result = JbakeDesignSystemGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_PAGE_MARKER,
                "templates/blog.thyme → post-header",
            ),
        )
    }

    @Test
    fun `verify reports the missing jbake directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-jbake-ds-${System.nanoTime()}")

        val result = JbakeDesignSystemGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            JbakeDesignSystemViolation(
                JbakeDesignSystemGuard.MISSING_DIRECTORY,
                JbakeDesignSystemGuard.MISSING_DIRECTORY,
            ),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria site`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = JbakeDesignSystemGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Design system violations: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    private fun page(markers: List<String> = INDEX_MARKERS): String {
        val body = markers.joinToString("") { """<div class="$it"></div>""" }
        return """
            <html>
            <body>
            <div th:replace="menu.thyme::menu"/>
            <div th:replace="footer.thyme::footer"/>
            $body
            </body>
            </html>
            """.trimIndent()
    }

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-jbake-ds-test-${System.nanoTime()}")

        File(dir, "maquette/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "jbake/assets/css/style.css").also { it.parentFile.mkdirs() }.writeText(CSS)
        File(dir, "jbake/templates/header.thyme")
            .also { it.parentFile.mkdirs() }
            .writeText("""<head th:fragment="head"><meta name="viewport" content="width=device-width, initial-scale=1.0"/></head>""")
        File(dir, "jbake/templates/index.thyme").also { it.parentFile.mkdirs() }.writeText(page())
        File(dir, "jbake/templates/catalogue.thyme").writeText(page(markers = CATALOGUE_MARKERS))
        File(dir, "jbake/templates/support.thyme").writeText(page(markers = SUPPORT_MARKERS))
        File(dir, "jbake/templates/panier.thyme").writeText(page(markers = TUNNEL_MARKERS))
        File(dir, "jbake/templates/details.thyme").writeText(page(markers = TUNNEL_HEADER_MARKER))
        File(dir, "jbake/templates/suivi.thyme").writeText(page(markers = SUIVI_MARKERS))
        File(dir, "jbake/templates/confirmation.thyme").writeText(page(markers = TUNNEL_MARKERS))
        File(dir, "jbake/templates/blog.thyme").writeText(page(markers = BLOG_MARKERS))

        return dir
    }

    private companion object {
        private val INDEX_MARKERS = listOf("hero-panel", "stats-band", "promise-grid", "audience-split")
        private val CATALOGUE_MARKERS = listOf("catalogue-header", "catalogue-tabs", "financing-grid")
        private val SUPPORT_MARKERS = listOf("support-layout", "contact-form-card", "notes-card")
        private val TUNNEL_MARKERS = listOf("tunnel-header", "card-body")
        private val TUNNEL_HEADER_MARKER = listOf("tunnel-header")
        private val SUIVI_MARKERS = listOf("tunnel-header", "card-body")
        private val BLOG_MARKERS = listOf("post-header", "card-body")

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

            body:has(.brand-hero) .brand-text { opacity: 0; }
            #scrollToTopBtn { padding: 0; }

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
