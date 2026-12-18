package bakery.talaria.deploy

import java.io.File

data class ContactFormViolation(
    val kind: String,
    val detail: String,
)

data class ContactFormReport(
    val violations: List<ContactFormViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the shared contact-form plumbing the site and the prototype both ship.
 *
 * The form is duplicated across three sources — `jbake/templates/contact.thyme`,
 * `jbake/templates/support.thyme` and the mirrored `maquette/support.html` — and
 * `js/contact.js` drives all three. A defect fixed in one copy silently survives
 * in the others: that is exactly how the invisible success toast (S-057) landed
 * on `contact.thyme` only. This guard makes the shared contract hold everywhere.
 *
 * Contract today: the success message carries `class="toast show"`.
 *
 * `.toast` is `opacity: 0` by design (it is revealed by adding `.show`), but
 * `contact.js` only flips `style.display` — it never toggles the class. A copy
 * that ships `class="toast"` therefore shows nothing when a message is sent.
 */
class ContactFormGuard {
    fun verify(projectDir: File): ContactFormReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return ContactFormReport(
                listOf(ContactFormViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val violations =
            buildList {
                addAll(pageViolations(projectDir))
                addAll(wiringViolations(projectDir))
                addAll(moduleViolations(projectDir))
                addAll(leakedKeyViolations(projectDir))
            }
        return ContactFormReport(violations)
    }

    /** Every contact-form copy must carry the toast contract and the Turnstile mounts. */
    private fun pageViolations(projectDir: File): List<ContactFormViolation> =
        CONTACT_PAGES.flatMap { page ->
            val source = projectDir.resolve(page)
            if (!source.exists() || !source.isFile) {
                emptyList()
            } else {
                val html = source.readText()
                invisibleToastViolations(page, html) +
                    missingTurnstileViolations(page, html)
            }
        }

    /**
     * The Turnstile widget needs a mount point and a hidden field for the token
     * `js/turnstile.js` writes and `js/contact.js` reads. A copy that drops either
     * one leaves the form without a token — which, once armed, blocks submission.
     */
    private fun missingTurnstileViolations(
        page: String,
        html: String,
    ): List<ContactFormViolation> {
        if (!html.contains(CONTACT_FORM_ID)) {
            return emptyList()
        }
        val violations = mutableListOf<ContactFormViolation>()
        if (!html.contains(TURNSTILE_MOUNT)) {
            violations += ContactFormViolation(MISSING_TURNSTILE_MOUNT, "$page → cf-turnstile-mount")
        }
        if (!html.contains(TURNSTILE_TOKEN_FIELD)) {
            violations += ContactFormViolation(MISSING_TURNSTILE_TOKEN_FIELD, "$page → cf_turnstile_token")
        }
        return violations
    }

    /**
     * The shared footer fragment must load the Turnstile modules, in order:
     * placeholder config → resolver (mirroring the Firebase bootstrap).
     */
    private fun wiringViolations(projectDir: File): List<ContactFormViolation> {
        val footer = projectDir.resolve(FOOTER_TEMPLATE)
        if (!footer.exists() || !footer.isFile) {
            return emptyList()
        }
        val text = footer.readText()
        return TURNSTILE_WIRING
            .filterNot { text.contains(it) }
            .map { ContactFormViolation(MISSING_TURNSTILE_WIRING, "$FOOTER_TEMPLATE → $it") }
    }

    private fun moduleViolations(projectDir: File): List<ContactFormViolation> =
        TURNSTILE_MODULES
            .map { projectDir.resolve(it) }
            .filterNot { it.exists() && it.isFile }
            .map { ContactFormViolation(MISSING_TURNSTILE_MODULE, projectDir.relativize(it)) }

    /**
     * The committed placeholder carries no site key: the deployment injects the
     * real one at publish time. A `0x` site-key literal in a committed source is a
     * leak (mirrors the Firebase anti-secret rule).
     */
    private fun leakedKeyViolations(projectDir: File): List<ContactFormViolation> =
        LEAK_GUARDED_FILES
            .map { projectDir.resolve(it) }
            .filter { it.exists() && it.isFile }
            .filter { SITE_KEY_PATTERN.containsMatchIn(it.readText()) }
            .map { ContactFormViolation(LEAKED_TURNSTILE_SECRET, projectDir.relativize(it)) }

    private fun File.relativize(file: File): String = toPath().relativize(file.toPath()).toString().replace('\\', '/')

    /**
     * The success toast must be born revealed: `.toast` is transparent until
     * `.show` is present, and `contact.js` never adds it.
     */
    private fun invisibleToastViolations(
        page: String,
        html: String,
    ): List<ContactFormViolation> {
        val marker = """id="contact-success-message""""
        if (!html.contains(marker)) {
            return emptyList()
        }
        val tag =
            TAG_PATTERN
                .findAll(html)
                .firstOrNull { it.value.contains(marker) }
                ?.value
                .orEmpty()
        return if (TOAST_SHOW_PATTERN.containsMatchIn(tag)) {
            emptyList()
        } else {
            listOf(ContactFormViolation(INVISIBLE_SUCCESS_TOAST, "$page → contact-success-message"))
        }
    }

    companion object {
        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"
        const val INVISIBLE_SUCCESS_TOAST = "invisible-success-toast"
        const val MISSING_TURNSTILE_MOUNT = "missing-turnstile-mount"
        const val MISSING_TURNSTILE_TOKEN_FIELD = "missing-turnstile-token-field"
        const val MISSING_TURNSTILE_WIRING = "missing-turnstile-wiring"
        const val MISSING_TURNSTILE_MODULE = "missing-turnstile-module"
        const val LEAKED_TURNSTILE_SECRET = "leaked-turnstile-secret"

        /**
         * The three copies of the same hardened contact form: the editorial page
         * and the support page of the site, plus the prototype the site mirrors.
         */
        private val CONTACT_PAGES =
            listOf(
                "jbake/templates/contact.thyme",
                "jbake/templates/support.thyme",
                "maquette/support.html",
            )

        private const val CONTACT_FORM_ID = """id="contact-form""""
        private const val TURNSTILE_MOUNT = """id="cf-turnstile-mount""""
        private const val TURNSTILE_TOKEN_FIELD = """name="cf_turnstile_token""""
        private const val FOOTER_TEMPLATE = "jbake/templates/footer.thyme"

        /** Modules the footer must load, in order (placeholder first). */
        private val TURNSTILE_WIRING =
            listOf(
                "turnstile-config.local.js",
                "turnstile.js",
            )

        /** The Turnstile modules the site must ship (prototype mirrored by parity). */
        private val TURNSTILE_MODULES =
            listOf(
                "jbake/assets/js/turnstile.js",
                "jbake/assets/js/turnstile-config.local.js",
            )

        /** Committed sources that must never carry a Cloudflare site-key literal. */
        private val LEAK_GUARDED_FILES =
            listOf(
                "jbake/assets/js/turnstile-config.local.js",
            )

        private val TAG_PATTERN = Regex("""<[a-zA-Z][^>]*>""")
        private val TOAST_SHOW_PATTERN = Regex("""class="[^"]*\btoast\b[^"]*\bshow\b[^"]*"""")
        private val SITE_KEY_PATTERN = Regex("""0x[A-Za-z0-9]{10,}""")
    }
}
