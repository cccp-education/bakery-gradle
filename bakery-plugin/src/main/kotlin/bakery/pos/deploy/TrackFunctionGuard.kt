package bakery.pos.deploy

import java.io.File

public data class TrackFunctionViolation(
    val kind: String,
    val detail: String,
)

public data class TrackFunctionReport(
    val violations: List<TrackFunctionViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the `suivi` Cloud Function contract (EPIC T-PAYMENT, US-4, D7).
 *
 * The shop has no authenticated area: `suivi.html` finds a learner's orders by
 * the `TC-` id or by the e-mail/phone typed at checkout. The Firestore rules
 * deny any client listing (US-2), so the tracking must run **server-side**
 * through a callable — otherwise the browser could enumerate every order.
 *
 * This guard locks the committed function artifacts (hermetic: it parses the
 * files, it never runs node, npm, the Firebase CLI or an emulator):
 *   - `functions/lib/track.js` resolves the query (`trackOrders`/`mergeUnique`);
 *   - `functions/index.js` registers the `suivi` callable and reads `orders`;
 *   - `firebase.json` declares the `functions` source with the `nodejs20`
 *     runtime (aligned on `cheroliv.com`);
 *   - no service-account secret is committed with the function.
 *
 * The real deployment and the E2E run (US-7) stay pilot actions; Cercle 1 locks
 * the declaration, exactly as `CheckoutFunctionGuard` does for `checkout`.
 */
public class TrackFunctionGuard {
    public fun verify(projectDir: File): TrackFunctionReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return TrackFunctionReport(
                listOf(TrackFunctionViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val trackFile = projectDir.resolve(TRACK_MODULE)
        val entryFile = projectDir.resolve(ENTRY_POINT)
        val firebaseJson = projectDir.resolve(FIREBASE_JSON)

        val violations =
            buildList {
                if (!trackFile.exists() || !trackFile.isFile) {
                    add(TrackFunctionViolation(MISSING_TRACK_MODULE, TRACK_MODULE))
                }
                if (!entryFile.exists() || !entryFile.isFile) {
                    add(TrackFunctionViolation(MISSING_ENTRY_POINT, ENTRY_POINT))
                }

                if (trackFile.isFile) {
                    addAll(trackViolations(trackFile.readText()))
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
                            trackFile.takeIf { it.isFile },
                            entryFile.takeIf { it.isFile },
                            firebaseJson.takeIf { it.isFile },
                        ),
                    ),
                )
            }

        return TrackFunctionReport(violations)
    }

    private fun trackViolations(source: String): List<TrackFunctionViolation> =
        TRACK_SURFACE
            .filterNot { source.contains(it) }
            .map { TrackFunctionViolation(TRACK_SURFACE_INCOMPLETE, "$TRACK_MODULE → missing $it") }

    private fun entryPointViolations(source: String): List<TrackFunctionViolation> =
        buildList {
            if (!CALLABLE_NAME.containsMatchIn(source)) {
                add(TrackFunctionViolation(CALLABLE_NOT_REGISTERED, "$ENTRY_POINT → suivi callable"))
            }
            if (!ORDERS_COLLECTION.containsMatchIn(source)) {
                add(TrackFunctionViolation(ORDERS_NOT_READ, "$ENTRY_POINT → orders read"))
            }
        }

    private fun firebaseConfigViolations(text: String): List<TrackFunctionViolation> {
        val parsed =
            parseJson(text)
                ?: return listOf(TrackFunctionViolation(INVALID_JSON, FIREBASE_JSON))
        val functions =
            parsed["functions"] as? Map<*, *>
                ?: return listOf(TrackFunctionViolation(MISSING_FUNCTIONS_REFERENCE, "$FIREBASE_JSON → functions"))
        val violations = mutableListOf<TrackFunctionViolation>()
        if (functions["source"] != FUNCTIONS_SOURCE) {
            violations +=
                TrackFunctionViolation(
                    MISSING_FUNCTIONS_REFERENCE,
                    "$FIREBASE_JSON → functions.source",
                )
        }
        if (functions["runtime"] != RUNTIME) {
            violations += TrackFunctionViolation(WRONG_RUNTIME, "$FIREBASE_JSON → functions.runtime")
        }
        return violations
    }

    private fun leakedSecretViolations(files: List<File>): List<TrackFunctionViolation> =
        files.flatMap { file ->
            val text =
                try {
                    file.readText()
                } catch (_: Exception) {
                    return@flatMap emptyList()
                }
            SECRET_PATTERNS
                .filter { text.contains(it) }
                .map { TrackFunctionViolation(LEAKED_SECRET, "${file.name} → $it") }
        }

    private fun parseJson(text: String): Map<*, *>? =
        try {
            @Suppress("UNCHECKED_CAST")
            MAPPER.readValue(text, Map::class.java) as Map<*, *>
        } catch (_: Exception) {
            null
        }

    public companion object {
        public const val TRACK_MODULE: String = "functions/lib/track.js"
        public const val ENTRY_POINT: String = "functions/index.js"
        public const val FIREBASE_JSON: String = "firebase.json"

        public const val FUNCTIONS_SOURCE: String = "functions"
        public const val RUNTIME: String = "nodejs20"
        public const val SUIVI_CALLABLE: String = "suivi"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_TRACK_MODULE: String = "missing-tracking-module"
        public const val MISSING_ENTRY_POINT: String = "missing-function-entry-point"
        public const val MISSING_FUNCTIONS_REFERENCE: String = "missing-functions-reference"
        public const val INVALID_JSON: String = "invalid-json"
        public const val TRACK_SURFACE_INCOMPLETE: String = "tracking-surface-incomplete"
        public const val CALLABLE_NOT_REGISTERED: String = "callable-not-registered"
        public const val ORDERS_NOT_READ: String = "orders-not-read"
        public const val WRONG_RUNTIME: String = "wrong-functions-runtime"
        public const val LEAKED_SECRET: String = "leaked-secret"

        /**
         * The primitives the tracking module must expose: the pure resolver and
         * the de-duplicating merge the e-mail/phone lookup relies on.
         */
        public val TRACK_SURFACE: List<String> =
            listOf(
                "trackOrders",
                "mergeUnique",
            )

        /** The entry point must register the literal `'suivi'` callable name. */
        private val CALLABLE_NAME = Regex("""['"]suivi['"]""")

        /** The entry point must read the literal `'orders'` collection. */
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
