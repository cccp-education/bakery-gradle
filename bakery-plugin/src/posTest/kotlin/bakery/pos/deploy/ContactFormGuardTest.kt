package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class ContactFormGuardTest {
    @Test
    fun `verify passes when the contact forms carry the hardened plumbing`() {
        val result = ContactFormGuard().verify(baseProject())

        assertThat(result.isSuccess)
            .withFailMessage("Contact form violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a success toast the stylesheet would keep invisible`() {
        val project = baseProject()
        File(project, "jbake/templates/support.thyme")
            .writeText(contactPage().replace("""class="toast show"""", """class="toast""""))

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.INVISIBLE_SUCCESS_TOAST,
                "jbake/templates/support.thyme → contact-success-message",
            ),
        )
    }

    @Test
    fun `verify reports a contact form that does not mount the Turnstile widget`() {
        val project = baseProject()
        File(project, "jbake/templates/contact.thyme")
            .writeText(contactPage().replace("""<div id="cf-turnstile-mount"></div>""", ""))

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_TURNSTILE_MOUNT,
                "jbake/templates/contact.thyme → cf-turnstile-mount",
            ),
        )
    }

    @Test
    fun `verify reports a contact form that does not carry the token field`() {
        val project = baseProject()
        File(project, "jbake/templates/support.thyme")
            .writeText(contactPage().replace("""<input type="hidden" name="cf_turnstile_token" value="" />""", ""))

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_TURNSTILE_TOKEN_FIELD,
                "jbake/templates/support.thyme → cf_turnstile_token",
            ),
        )
    }

    @Test
    fun `verify reports a footer that dropped the Turnstile bootstrap`() {
        val project = baseProject()
        File(project, "jbake/templates/footer.thyme")
            .writeText(footer().replace("""<script src="js/turnstile.js"></script>""", ""))

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_TURNSTILE_WIRING,
                "jbake/templates/footer.thyme → turnstile.js",
            ),
        )
    }

    @Test
    fun `verify reports the missing Turnstile modules on the site`() {
        val project = baseProject()
        File(project, "jbake/assets/js/turnstile.js").delete()
        File(project, "jbake/assets/js/turnstile-config.local.js").delete()

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_TURNSTILE_MODULE,
                "jbake/assets/js/turnstile.js",
            ),
        )
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_TURNSTILE_MODULE,
                "jbake/assets/js/turnstile-config.local.js",
            ),
        )
    }

    @Test
    fun `verify reports a committed Turnstile site key`() {
        val project = baseProject()
        File(project, "jbake/assets/js/turnstile-config.local.js")
            .writeText("""window.__TURNSTILE_CONFIG__ = { siteKey: "0x0000000000000000000000" };""")

        val result = ContactFormGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.LEAKED_TURNSTILE_SECRET,
                "jbake/assets/js/turnstile-config.local.js",
            ),
        )
    }

    @Test
    fun `verify reports the missing contact form directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-contact-${System.nanoTime()}")

        val result = ContactFormGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations).contains(
            ContactFormViolation(
                ContactFormGuard.MISSING_PROJECT_DIRECTORY,
                ContactFormGuard.MISSING_PROJECT_DIRECTORY,
            ),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria site`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = ContactFormGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Contact form violations: ${result.violations}")
            .isTrue
    }

    // --- fixtures ---------------------------------------------------------

    /** A minimal hardened contact page: form + honeypot + Turnstile mount + token + toast. */
    private fun contactPage(toastClasses: String = "toast show"): String =
        """
        <html>
        <body>
        <div class="contact-form-card">
            <form id="contact-form">
                <input type="text" name="hp_name" tabindex="-1" autocomplete="off" />
                <div id="cf-turnstile-mount"></div>
                <input type="hidden" name="cf_turnstile_token" value="" />
                <button type="submit">Envoyer</button>
                <div id="contact-success-message" class="$toastClasses" role="alert" style="display:none">ok</div>
                <div id="contact-error-message" role="alert" style="display:none">ko</div>
            </form>
        </div>
        </body>
        </html>
        """.trimIndent()

    private fun footer(): String =
        """
        <div th:fragment="footer">
        <div id="site-footer"></div>
        <script src="js/firebase-config.local.js"></script>
        <script src="js/turnstile-config.local.js"></script>
        <script src="js/turnstile.js"></script>
        </div>
        """.trimIndent()

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-contact-test-${System.nanoTime()}")

        File(dir, "maquette/support.html").also { it.parentFile.mkdirs() }.writeText(contactPage())
        File(dir, "maquette/js/turnstile.js").also { it.parentFile.mkdirs() }.writeText("// module")
        File(dir, "maquette/js/turnstile-config.local.js").writeText("window.__TURNSTILE_CONFIG__ = null;")
        File(dir, "jbake/templates/support.thyme").also { it.parentFile.mkdirs() }.writeText(contactPage())
        File(dir, "jbake/templates/contact.thyme").writeText(contactPage())
        File(dir, "jbake/templates/footer.thyme").writeText(footer())
        File(dir, "jbake/assets/js/turnstile.js").also { it.parentFile.mkdirs() }.writeText("// module")
        File(dir, "jbake/assets/js/turnstile-config.local.js").writeText("window.__TURNSTILE_CONFIG__ = null;")
        File(dir, "site.yml.example").writeText("turnstile:\n  siteKey: \"YOUR_SITE_KEY\"")

        return dir
    }
}
