package bakery.talaria.deploy

import java.io.File

data class ContactFunctionViolation(
    val kind: String,
    val detail: String,
)

data class ContactFunctionReport(
    val violations: List<ContactFunctionViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the `onContactMessage` Cloud Function contract (EPIC T-PAYMENT, US-5).
 *
 * The contact form writes `contact_messages` but nobody reads it today (except
 * the emulator, US-7). The site must be **notified** of a new message or the
 * learner is silently ignored — so this guard locks the committed declaration:
 *   - `functions/lib/contact.js` builds the notification (`buildNotification`,
 *     the `ANONYMOUS` fallback) — a pure, testable twin of
 *     `talaria.forms.ContactNotifier`;
 *   - `functions/index.js` registers the `onContactMessage` trigger on the
 *     `contact_messages/{docId}` document and ships a mail transport
 *     (nodemailer);
 *   - `functions/package.json` declares the `nodemailer` dependency;
 *   - no service-account secret nor mail password is committed with the function.
 *
 * Hermetic: it parses the files, it never runs node, npm, the Firebase CLI or an
 * emulator. The real deployment and the E2E run (US-7) stay pilot actions.
 */
class ContactFunctionGuard {
    fun verify(projectDir: File): ContactFunctionReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return ContactFunctionReport(
                listOf(ContactFunctionViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val builderFile = projectDir.resolve(BUILDER_MODULE)
        val entryFile = projectDir.resolve(ENTRY_POINT)
        val packageFile = projectDir.resolve(PACKAGE_JSON)

        val violations =
            buildList {
                if (!builderFile.exists() || !builderFile.isFile) {
                    add(ContactFunctionViolation(MISSING_BUILDER_MODULE, BUILDER_MODULE))
                }
                if (!entryFile.exists() || !entryFile.isFile) {
                    add(ContactFunctionViolation(MISSING_ENTRY_POINT, ENTRY_POINT))
                }
                if (!packageFile.exists() || !packageFile.isFile) {
                    add(ContactFunctionViolation(MISSING_PACKAGE, PACKAGE_JSON))
                }

                if (builderFile.isFile) {
                    addAll(builderViolations(builderFile.readText()))
                }
                if (entryFile.isFile) {
                    addAll(entryPointViolations(entryFile.readText()))
                }
                if (packageFile.isFile) {
                    addAll(packageViolations(packageFile.readText()))
                }

                addAll(
                    leakedSecretViolations(
                        listOfNotNull(
                            builderFile.takeIf { it.isFile },
                            entryFile.takeIf { it.isFile },
                            packageFile.takeIf { it.isFile },
                        ),
                    ),
                )
            }

        return ContactFunctionReport(violations)
    }

    private fun builderViolations(source: String): List<ContactFunctionViolation> =
        BUILDER_SURFACE
            .filterNot { source.contains(it) }
            .map { ContactFunctionViolation(BUILDER_SURFACE_INCOMPLETE, "$BUILDER_MODULE → missing $it") }

    private fun entryPointViolations(source: String): List<ContactFunctionViolation> =
        buildList {
            if (!TRIGGER_NAME.containsMatchIn(source)) {
                add(ContactFunctionViolation(TRIGGER_NOT_REGISTERED, "$ENTRY_POINT → $TRIGGER_LITERAL"))
            }
            if (!DOCUMENT_PATTERN.containsMatchIn(source)) {
                add(ContactFunctionViolation(DOCUMENT_NOT_WATCHED, "$ENTRY_POINT → $CONTACT_COLLECTION/{docId}"))
            }
            if (!source.contains(MAIL_TRANSPORT)) {
                add(ContactFunctionViolation(MAIL_TRANSPORT_MISSING, "$ENTRY_POINT → $MAIL_TRANSPORT"))
            }
        }

    private fun packageViolations(text: String): List<ContactFunctionViolation> {
        val parsed =
            parseJson(text)
                ?: return listOf(ContactFunctionViolation(INVALID_JSON, PACKAGE_JSON))
        val dependencies =
            parsed["dependencies"] as? Map<*, *>
                ?: return listOf(ContactFunctionViolation(MISSING_MAIL_DEPENDENCY, "$PACKAGE_JSON → dependencies"))
        if (!dependencies.containsKey(MAIL_DEPENDENCY)) {
            return listOf(ContactFunctionViolation(MISSING_MAIL_DEPENDENCY, "$PACKAGE_JSON → $MAIL_DEPENDENCY"))
        }
        return emptyList()
    }

    private fun leakedSecretViolations(files: List<File>): List<ContactFunctionViolation> =
        files.flatMap { file ->
            val text =
                try {
                    file.readText()
                } catch (_: Exception) {
                    return@flatMap emptyList()
                }
            SECRET_PATTERNS
                .filter { text.contains(it) }
                .map { ContactFunctionViolation(LEAKED_SECRET, "${file.name} → $it") }
        }

    private fun parseJson(text: String): Map<*, *>? =
        try {
            @Suppress("UNCHECKED_CAST")
            MAPPER.readValue(text, Map::class.java) as Map<*, *>
        } catch (_: Exception) {
            null
        }

    companion object {
        const val BUILDER_MODULE = "functions/lib/contact.js"
        const val ENTRY_POINT = "functions/index.js"
        const val PACKAGE_JSON = "functions/package.json"
        const val CONTACT_COLLECTION = "contact_messages"
        const val CONTACT_TRIGGER = "onContactMessage"
        const val MAIL_TRANSPORT = "nodemailer"
        const val MAIL_DEPENDENCY = "nodemailer"

        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"
        const val MISSING_BUILDER_MODULE = "missing-notification-builder"
        const val MISSING_ENTRY_POINT = "missing-function-entry-point"
        const val MISSING_PACKAGE = "missing-functions-package"
        const val INVALID_JSON = "invalid-json"
        const val BUILDER_SURFACE_INCOMPLETE = "notification-surface-incomplete"
        const val TRIGGER_NOT_REGISTERED = "trigger-not-registered"
        const val DOCUMENT_NOT_WATCHED = "document-not-watched"
        const val MAIL_TRANSPORT_MISSING = "mail-transport-missing"
        const val MISSING_MAIL_DEPENDENCY = "missing-mail-dependency"
        const val LEAKED_SECRET = "leaked-secret"

        /**
         * The primitives the notification builder must expose: the builder and
         * the anonymous fallback the subject relies on.
         */
        val BUILDER_SURFACE =
            listOf(
                "buildNotification",
                "ANONYMOUS",
            )

        private const val TRIGGER_LITERAL = "does not register the 'onContactMessage' trigger"

        /** The entry point must name the trigger (directly or via a constant). */
        private val TRIGGER_NAME = Regex("""['"]onContactMessage['"]""")

        /** The entry point must watch the `contact_messages/{docId}` document. */
        private val DOCUMENT_PATTERN = Regex("""contact_messages/\{docId\}""")

        /**
         * Secrets that must never be committed with the function: the service
         * account private key and the Gmail app password (a 16-char token
         * assigned to `GMAIL_APP_PASSWORD`).
         */
        private val SECRET_PATTERNS =
            listOf(
                "private_key",
                "BEGIN PRIVATE KEY",
                "service_account",
                "GMAIL_APP_PASSWORD = '",
                "GMAIL_APP_PASSWORD = \"",
            )

        private val MAPPER =
            com.fasterxml.jackson.databind
                .ObjectMapper()
    }
}
