package bakery.pos.deploy

import java.io.File

public data class CheckoutFunctionViolation(
    val kind: String,
    val detail: String,
)

public data class CheckoutFunctionReport(
    val violations: List<CheckoutFunctionViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the `checkout` Cloud Function contract (EPIC T-PAYMENT, US-3, D6).
 *
 * The client gateway (`firebase-payment-gateway.js`) sends only `items` +
 * `contact` and trusts the callable's answer. That trust is only sound if the
 * server actually **exists**, **recomputes the price** from an authoritative
 * catalogue and **persists a PAID order** — otherwise the browser would be the
 * price authority and a tampered cart would buy anything for nothing.
 *
 * This guard locks the committed function artifacts (hermetic: it parses the
 * files, it never runs node, npm, the Firebase CLI or an emulator):
 *   - `functions/index.js` registers the `checkout` callable, verifies the payment
 *     **before** applying it, and writes `orders`;
 *   - `functions/lib/checkout.js` is the canonical catalogue carrying
 *     `PRICE_PER_MODULE`/`MODULES_PER_FORMATION`, the PENDING order builder and the
 *     only PAID transition (`applyPayment`);
 *   - `functions/lib/payment.js` verifies the provider payment server-side and
 *     fails closed when no provider is configured;
 *   - `functions/package.json` declares the runtime manifest;
 *   - `firebase.json` declares the `functions` source with the `nodejs20`
 *     runtime (aligned on `cheroliv.com`);
 *   - no service-account secret is committed with the function.
 *
 * The real deployment and the E2E run (US-7) stay pilot actions; Cercle 1 locks
 * the declaration, exactly as `FirestoreContractGuard` does for the rules.
 */
public class CheckoutFunctionGuard {
    public fun verify(projectDir: File): CheckoutFunctionReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return CheckoutFunctionReport(
                listOf(CheckoutFunctionViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val catalogFile = projectDir.resolve(CATALOG_MODULE)
        val paymentFile = projectDir.resolve(PAYMENT_MODULE)
        val entryFile = projectDir.resolve(ENTRY_POINT)
        val packageFile = projectDir.resolve(PACKAGE_JSON)
        val firebaseJson = projectDir.resolve(FIREBASE_JSON)

        val violations =
            buildList {
                if (!catalogFile.exists() || !catalogFile.isFile) {
                    add(CheckoutFunctionViolation(MISSING_CATALOG, CATALOG_MODULE))
                }
                if (!paymentFile.exists() || !paymentFile.isFile) {
                    add(CheckoutFunctionViolation(MISSING_PAYMENT_MODULE, PAYMENT_MODULE))
                }
                if (!entryFile.exists() || !entryFile.isFile) {
                    add(CheckoutFunctionViolation(MISSING_ENTRY_POINT, ENTRY_POINT))
                }
                if (!packageFile.exists() || !packageFile.isFile) {
                    add(CheckoutFunctionViolation(MISSING_PACKAGE, PACKAGE_JSON))
                }

                if (catalogFile.isFile) {
                    addAll(catalogViolations(catalogFile.readText()))
                }
                if (paymentFile.isFile) {
                    addAll(paymentViolations(paymentFile.readText()))
                }
                if (entryFile.isFile) {
                    addAll(entryPointViolations(entryFile.readText()))
                }
                if (firebaseJson.isFile) {
                    addAll(firebaseConfigViolations(firebaseJson.readText()))
                }

                addAll(
                    leakedSecretViolations(
                        listOfNotNull(
                            catalogFile.takeIf { it.isFile },
                            paymentFile.takeIf { it.isFile },
                            entryFile.takeIf { it.isFile },
                            packageFile.takeIf { it.isFile },
                            firebaseJson.takeIf { it.isFile },
                        ),
                    ),
                )
            }

        return CheckoutFunctionReport(violations)
    }

    private fun catalogViolations(source: String): List<CheckoutFunctionViolation> =
        FUNCTION_SURFACE
            .filterNot { source.contains(it) }
            .map { CheckoutFunctionViolation(PRICE_NOT_AUTHORITATIVE, "$CATALOG_MODULE → missing $it") }

    private fun paymentViolations(source: String): List<CheckoutFunctionViolation> =
        PAYMENT_SURFACE
            .filterNot { source.contains(it) }
            .map { CheckoutFunctionViolation(PAYMENT_NOT_FAIL_CLOSED, "$PAYMENT_MODULE → missing $it") }

    private fun entryPointViolations(source: String): List<CheckoutFunctionViolation> =
        buildList {
            if (!CALLABLE_NAME.containsMatchIn(source)) {
                add(CheckoutFunctionViolation(CALLABLE_NOT_REGISTERED, "$ENTRY_POINT → $CALLABLE_REGISTRATION_MISSING"))
            }
            if (!ORDERS_COLLECTION.containsMatchIn(source)) {
                add(CheckoutFunctionViolation(ORDERS_NOT_PERSISTED, "$ENTRY_POINT → $ORDERS_WRITE_MISSING"))
            }
            // US-8 BS-2 — the payment is confirmed either inline (BS-1 fail-closed)
            // or by the signed webhook handler; one of the two must be wired.
            if (!source.contains(PAYMENT_VERIFICATION) && !source.contains(PAYMENT_HANDLER)) {
                add(
                    CheckoutFunctionViolation(
                        PAYMENT_NOT_FAIL_CLOSED,
                        "$ENTRY_POINT → missing $PAYMENT_VERIFICATION or $PAYMENT_HANDLER",
                    ),
                )
            }
            // US-8 BS-2 — the callable must never mint a PAID order itself:
            // `applyPayment` belongs to the webhook, never to the callable.
            if (source.contains("$PAYMENT_APPLICATION(")) {
                add(
                    CheckoutFunctionViolation(
                        PAYMENT_APPLIED_IN_CALLABLE,
                        "$ENTRY_POINT → $PAYMENT_APPLICATION must stay in the webhook handler",
                    ),
                )
            }
        }

    private fun firebaseConfigViolations(text: String): List<CheckoutFunctionViolation> {
        val parsed =
            parseJson(text)
                ?: return listOf(CheckoutFunctionViolation(INVALID_JSON, FIREBASE_JSON))
        val functions =
            parsed["functions"] as? Map<*, *>
                ?: return listOf(CheckoutFunctionViolation(MISSING_FUNCTIONS_REFERENCE, "$FIREBASE_JSON → functions"))
        val violations = mutableListOf<CheckoutFunctionViolation>()
        if (functions["source"] != FUNCTIONS_SOURCE) {
            violations +=
                CheckoutFunctionViolation(
                    MISSING_FUNCTIONS_REFERENCE,
                    "$FIREBASE_JSON → functions.source",
                )
        }
        if (functions["runtime"] != RUNTIME) {
            violations += CheckoutFunctionViolation(WRONG_RUNTIME, "$FIREBASE_JSON → functions.runtime")
        }
        return violations
    }

    private fun leakedSecretViolations(files: List<File>): List<CheckoutFunctionViolation> =
        files.flatMap { file ->
            val text =
                try {
                    file.readText()
                } catch (_: Exception) {
                    return@flatMap emptyList()
                }
            SECRET_PATTERNS
                .filter { text.contains(it) }
                .map { CheckoutFunctionViolation(LEAKED_SECRET, "${file.name} → $it") }
        }

    private fun parseJson(text: String): Map<*, *>? =
        try {
            @Suppress("UNCHECKED_CAST")
            MAPPER.readValue(text, Map::class.java) as Map<*, *>
        } catch (_: Exception) {
            null
        }

    public companion object {
        public const val CATALOG_MODULE: String = "functions/lib/checkout.js"
        public const val PAYMENT_MODULE: String = "functions/lib/payment.js"
        public const val ENTRY_POINT: String = "functions/index.js"
        public const val PACKAGE_JSON: String = "functions/package.json"
        public const val FIREBASE_JSON: String = "firebase.json"

        public const val FUNCTIONS_SOURCE: String = "functions"
        public const val RUNTIME: String = "nodejs20"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_CATALOG: String = "missing-canonical-catalogue"
        public const val MISSING_PAYMENT_MODULE: String = "missing-payment-confirmation"
        public const val MISSING_ENTRY_POINT: String = "missing-function-entry-point"
        public const val MISSING_PACKAGE: String = "missing-functions-package"
        public const val MISSING_FUNCTIONS_REFERENCE: String = "missing-functions-reference"
        public const val INVALID_JSON: String = "invalid-json"
        public const val PRICE_NOT_AUTHORITATIVE: String = "price-not-authoritative"
        public const val PAYMENT_NOT_FAIL_CLOSED: String = "payment-not-fail-closed"
        public const val CALLABLE_NOT_REGISTERED: String = "callable-not-registered"
        public const val ORDERS_NOT_PERSISTED: String = "orders-not-persisted"
        public const val WRONG_RUNTIME: String = "wrong-functions-runtime"
        public const val LEAKED_SECRET: String = "leaked-secret"

        /**
         * The primitives the canonical catalogue must expose: the two price
         * constants, the PENDING order builder and the only PAID transition.
         */
        public val FUNCTION_SURFACE: List<String> =
            listOf(
                "PRICE_PER_MODULE",
                "MODULES_PER_FORMATION",
                "STATUS_PENDING",
                "createOrderFromRequest",
                "applyPayment",
            )

        /**
         * The payment confirmation contract must expose the server-side verifier
         * and the sanitizer used before any PAID write.
         */
        public val PAYMENT_SURFACE: List<String> =
            listOf(
                "assertPaymentConfirmed",
                "verifyPaymentWithProvider",
            )

        /** US-8 BS-2 — verification happens in the webhook handler. */
        private const val PAYMENT_VERIFICATION = "verifyPaymentWithProvider"
        private const val PAYMENT_HANDLER = "handlePaymentEvent"
        private const val PAYMENT_APPLICATION = "applyPayment"
        public const val PAYMENT_APPLIED_IN_CALLABLE: String = "payment-applied-in-callable"

        private const val CALLABLE_REGISTRATION_MISSING = "does not register the 'checkout' callable"
        private const val ORDERS_WRITE_MISSING = "does not write the 'orders' collection"

        /** The entry point must register the literal `'checkout'` callable name. */
        private val CALLABLE_NAME = Regex("""['"]checkout['"]""")

        /** The entry point must persist into the literal `'orders'` collection. */
        private val ORDERS_COLLECTION = Regex("""['"]orders['"]""")

        private val SECRET_PATTERNS =
            listOf(
                "private_key",
                "BEGIN PRIVATE KEY",
                "service_account",
            )

        private val MAPPER =
            com.fasterxml.jackson.databind
                .ObjectMapper()
    }
}
