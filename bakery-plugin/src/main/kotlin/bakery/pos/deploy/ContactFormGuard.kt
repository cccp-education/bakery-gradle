package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class ContactFormViolation(
    val kind: String,
    val detail: String,
)

public data class ContactFormReport(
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
public class ContactFormGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val contact = spec.contact

    public fun verify(projectDir: File): ContactFormReport {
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
        contact.pages.flatMap { page ->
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
        if (!html.contains(contact.contactFormId)) {
            return emptyList()
        }
        val violations = mutableListOf<ContactFormViolation>()
        if (!html.contains(contact.turnstileMount)) {
            violations +=
                ContactFormViolation(MISSING_TURNSTILE_MOUNT, "$page → ${contact.turnstileMountName}")
        }
        if (!html.contains(contact.tokenField)) {
            violations +=
                ContactFormViolation(MISSING_TURNSTILE_TOKEN_FIELD, "$page → ${contact.tokenFieldName}")
        }
        return violations
    }

    /**
     * The shared footer fragment must load the Turnstile modules, in order:
     * placeholder config → resolver (mirroring the Firebase bootstrap).
     */
    private fun wiringViolations(projectDir: File): List<ContactFormViolation> {
        val footer = projectDir.resolve(contact.footerTemplate)
        if (!footer.exists() || !footer.isFile) {
            return emptyList()
        }
        val text = footer.readText()
        return contact.turnstileWiring
            .filterNot { text.contains(it) }
            .map { ContactFormViolation(MISSING_TURNSTILE_WIRING, "${contact.footerTemplate} → $it") }
    }

    private fun moduleViolations(projectDir: File): List<ContactFormViolation> =
        contact.turnstileModules
            .map { projectDir.resolve(it) }
            .filterNot { it.exists() && it.isFile }
            .map { ContactFormViolation(MISSING_TURNSTILE_MODULE, projectDir.relativize(it)) }

    /**
     * The committed placeholder carries no site key: the deployment injects the
     * real one at publish time. A `0x` site-key literal in a committed source is a
     * leak (mirrors the Firebase anti-secret rule).
     */
    private fun leakedKeyViolations(projectDir: File): List<ContactFormViolation> =
        contact.leakGuardedFiles
            .map { projectDir.resolve(it) }
            .filter { it.exists() && it.isFile }
            .filter { Regex(contact.siteKeyPattern).containsMatchIn(it.readText()) }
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
        val marker = """id="${contact.successMessageId}""""
        if (!html.contains(marker)) {
            return emptyList()
        }
        val tag =
            TAG_PATTERN
                .findAll(html)
                .firstOrNull { it.value.contains(marker) }
                ?.value
                .orEmpty()
        return if (Regex(contact.toastShowPattern).containsMatchIn(tag)) {
            emptyList()
        } else {
            listOf(
                ContactFormViolation(
                    INVISIBLE_SUCCESS_TOAST,
                    "$page → ${contact.successMessageName}",
                ),
            )
        }
    }

    public companion object {
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val INVISIBLE_SUCCESS_TOAST: String = "invisible-success-toast"
        public const val MISSING_TURNSTILE_MOUNT: String = "missing-turnstile-mount"
        public const val MISSING_TURNSTILE_TOKEN_FIELD: String = "missing-turnstile-token-field"
        public const val MISSING_TURNSTILE_WIRING: String = "missing-turnstile-wiring"
        public const val MISSING_TURNSTILE_MODULE: String = "missing-turnstile-module"
        public const val LEAKED_TURNSTILE_SECRET: String = "leaked-turnstile-secret"

        private val TAG_PATTERN = Regex("""<[a-zA-Z][^>]*>""")
    }
}
