package bakery.pos.deploy

import java.io.File

/**
 * EPIC T-FULFILLMENT, US-3 — the shop must never promise a delivery it cannot
 * honour.
 *
 * The legacy copy promised an **SMS** with a download link valid **24 hours**
 * (and a **Drive** folder in the old CADRAGE), while the product now sends a
 * personal **e-mail** with a **seven-day** access link (T-PAYMENT US-8 +
 * T-FULFILLMENT US-1). "Secure payment" is only true once the payment provider is
 * activated, so the claim is banned from the reference copy until then.
 *
 * Scope: the **reference locales** (`fr`, `en`) of `maquette/js/i18n.js` and the
 * static HTML — the twenty other dictionaries are produced by the i18n batch and
 * are tracked separately; a promise that is wrong in French cannot be right in
 * Urdu.
 */
public class FulfillmentGuard {
    public fun verify(projectDir: File): FulfillmentReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return FulfillmentReport(listOf(FulfillmentViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)))
        }

        val violations = mutableListOf<FulfillmentViolation>()
        val dictionary = projectDir.resolve(I18N_DICTIONARY)
        if (!dictionary.isFile) {
            violations += FulfillmentViolation(MISSING_FILE, I18N_DICTIONARY)
        } else {
            val reference = referenceLocales(dictionary.readText())
            FORBIDDEN.forEach { token ->
                if (reference.contains(token, ignoreCase = true)) {
                    violations += FulfillmentViolation(FALSE_PROMISE, "$I18N_DICTIONARY → '$token'")
                }
            }
        }

        TEMPLATES.forEach { path ->
            val file = projectDir.resolve(path)
            if (!file.isFile) {
                violations += FulfillmentViolation(MISSING_FILE, path)
            } else {
                val text = file.readText()
                FORBIDDEN.forEach { token ->
                    if (text.contains(token, ignoreCase = true)) {
                        violations += FulfillmentViolation(FALSE_PROMISE, "$path → '$token'")
                    }
                }
            }
        }

        return FulfillmentReport(violations)
    }

    /** Extracts the `fr` and `en` blocks (four-space locale headers). */
    private fun referenceLocales(text: String): String {
        val kept = StringBuilder()
        var current: String? = null
        text.lineSequence().forEach { line ->
            val match = LOCALE_HEADER.find(line)
            if (match != null) {
                current = match.groupValues[1]
            }
            if (current in REFERENCE_LOCALES) {
                kept.appendLine(line)
            }
        }
        return kept.toString()
    }

    public companion object {
        private val REFERENCE_LOCALES = setOf("fr", "en")
        private val FORBIDDEN =
            listOf(
                "(simulation)",
                "SMS",
                "24 heures",
                "24 hours",
                "Drive",
                "paiement sécurisé",
                "secure payment",
            )
        private val TEMPLATES =
            listOf(
                "maquette/panier.html",
                "maquette/confirmation.html",
                "maquette/index.html",
                // The footer is injected by the shared header module: its fallback copy
                // is served when a translation is missing, so it is reference copy.
                "maquette/js/header.js",
            )
        private val LOCALE_HEADER = Regex("""^ {4}([a-z]{2}): \{$""")

        public const val I18N_DICTIONARY: String = "maquette/js/i18n.js"
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_FILE: String = "missing-fulfillment-file"
        public const val FALSE_PROMISE: String = "false-delivery-promise"
    }
}

public data class FulfillmentViolation(
    val kind: String,
    val detail: String,
)

public data class FulfillmentReport(
    val violations: List<FulfillmentViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}
