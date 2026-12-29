package bakery.pos.deploy

import java.io.File

public data class ContactFunctionViolation(
    val kind: String,
    val detail: String,
)

public data class ContactFunctionReport(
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
 *     `bakery.pos.forms.ContactNotifier`;
 *   - `functions/index.js` registers the `onContactMessage` trigger on the
 *     `contact_messages/{docId}` document and ships a mail transport
 *     (nodemailer);
 *   - `functions/package.json` declares the `nodemailer` dependency;
 *   - no service-account secret nor mail password is committed with the function.
 *
 * Hermetic: it parses the files, it never runs node, npm, the Firebase CLI or an
 * emulator. The real deployment and the E2E run (US-7) stay pilot actions.
 */
public class ContactFunctionGuard {
    public fun verify(projectDir: File): ContactFunctionReport {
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

    public companion object {
        public const val BUILDER_MODULE: String = "functions/lib/contact.js"
        public const val ENTRY_POINT: String = "functions/index.js"
        public const val PACKAGE_JSON: String = "functions/package.json"
        public const val CONTACT_COLLECTION: String = "contact_messages"
        public const val CONTACT_TRIGGER: String = "onContactMessage"
        public const val MAIL_TRANSPORT: String = "nodemailer"
        public const val MAIL_DEPENDENCY: String = "nodemailer"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_BUILDER_MODULE: String = "missing-notification-builder"
        public const val MISSING_ENTRY_POINT: String = "missing-function-entry-point"
        public const val MISSING_PACKAGE: String = "missing-functions-package"
        public const val INVALID_JSON: String = "invalid-json"
        public const val BUILDER_SURFACE_INCOMPLETE: String = "notification-surface-incomplete"
        public const val TRIGGER_NOT_REGISTERED: String = "trigger-not-registered"
        public const val DOCUMENT_NOT_WATCHED: String = "document-not-watched"
        public const val MAIL_TRANSPORT_MISSING: String = "mail-transport-missing"
        public const val MISSING_MAIL_DEPENDENCY: String = "missing-mail-dependency"
        public const val LEAKED_SECRET: String = "leaked-secret"

        /**
         * The primitives the notification builder must expose: the builder and
         * the anonymous fallback the subject relies on.
         */
        public val BUILDER_SURFACE: List<String> =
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
