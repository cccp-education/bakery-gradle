package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File

public data class FirestoreViolation(
    val kind: String,
    val detail: String,
)

public data class FirestoreContractReport(
    val violations: List<FirestoreViolation>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the Firestore backend contract of the POS shop (EPIC T-PAYMENT, US-2).
 *
 * The site already talks to two collections through its injected adapters — the
 * order store writes `orders`, the contact form writes `contact_messages` — but
 * until now **nothing declared** the backend those writes target: no
 * `firebase.json`, no security rules, no indexes. Two failure modes stayed
 * invisible in Cercle 1:
 *
 *   - a collection the client writes but the rules do not govern is a *missing
 *     permission* discovered in production, when the first learner tries to pay;
 *   - `orders` is written by the Cloud Function only (decision D6/D7 — the
 *     server is the price authority), so a permissive client write rule would
 *     let a browser forge a `PAYE` order. The rules must deny it.
 *
 * The guard is hermetic: it parses the committed artifacts, it never reaches
 * the network and it never needs the Firebase CLI or an emulator. The emulator
 * run (US-7) stays a pilot action; Cercle 1 locks the *declaration*.
 *
 * Contract locked here:
 *   - `firebase.json` references `firestore.rules` and `firestore.indexes.json`;
 *   - every collection a client module talks to has a `match` block in the rules;
 *   - `orders` denies client writes (Function-only) **and client listings**
 *     (`allow list: if false`) — only the single-document read by known id stays
 *     allowed, so the browser can never enumerate the shop's orders (D7);
 *   - `contact_messages` allows public create, validated by a named function;
 *   - `orders` declares the `status`+`createdAt` composite and the `contact.email`/
 *     `contact.phone` search indexes;
 *   - no service-account secret is committed with the backend artifacts.
 */
public class FirestoreContractGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val firestore = spec.firestore
    private val orders = firestore.orders
    private val contactMessages = firestore.contactMessages

    public fun verify(projectDir: File): FirestoreContractReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return FirestoreContractReport(
                listOf(FirestoreViolation(MISSING_PROJECT_DIRECTORY, MISSING_PROJECT_DIRECTORY)),
            )
        }

        val firebaseJson = projectDir.resolve(FIREBASE_JSON)
        val rulesFile = projectDir.resolve(RULES_FILE)
        val indexesFile = projectDir.resolve(INDEXES_FILE)

        val violations =
            buildList {
                if (!firebaseJson.exists() || !firebaseJson.isFile) {
                    add(FirestoreViolation(MISSING_FIREBASE_CONFIG, FIREBASE_JSON))
                }
                if (!rulesFile.exists() || !rulesFile.isFile) {
                    add(FirestoreViolation(MISSING_RULES, RULES_FILE))
                }
                if (!indexesFile.exists() || !indexesFile.isFile) {
                    add(FirestoreViolation(MISSING_INDEXES, INDEXES_FILE))
                }

                if (firebaseJson.isFile) {
                    addAll(firebaseConfigViolations(firebaseJson.readText()))
                }
                if (rulesFile.isFile) {
                    addAll(rulesViolations(projectDir, rulesFile.readText()))
                }
                if (indexesFile.isFile) {
                    addAll(indexesViolations(indexesFile.readText()))
                }
                addAll(
                    leakedSecretViolations(
                        listOfNotNull(
                            firebaseJson.takeIf { it.isFile },
                            rulesFile.takeIf { it.isFile },
                            indexesFile.takeIf { it.isFile },
                        ),
                    ),
                )
            }

        return FirestoreContractReport(violations)
    }

    private fun firebaseConfigViolations(text: String): List<FirestoreViolation> {
        val parsed =
            parseJson(text)
                ?: return listOf(FirestoreViolation(INVALID_JSON, FIREBASE_JSON))
        val firestore =
            parsed["firestore"] as? Map<*, *>
                ?: return listOf(FirestoreViolation(MISSING_FIRESTORE_REFERENCE, FIREBASE_JSON))
        val violations = mutableListOf<FirestoreViolation>()
        if (firestore["rules"] == null) {
            violations += FirestoreViolation(MISSING_FIRESTORE_REFERENCE, "$FIREBASE_JSON → rules")
        }
        if (firestore["indexes"] == null) {
            violations += FirestoreViolation(MISSING_FIRESTORE_REFERENCE, "$FIREBASE_JSON → indexes")
        }
        return violations
    }

    private fun rulesViolations(
        projectDir: File,
        rules: String,
    ): List<FirestoreViolation> {
        val violations = mutableListOf<FirestoreViolation>()

        val declared = declaredCollections(rules)
        val expected = (firestore.knownCollections + clientCollectionsOf(projectDir)).distinct()
        expected
            .filterNot { it in declared }
            .forEach {
                violations += FirestoreViolation(MISSING_COLLECTION_RULE, "$RULES_FILE → $it")
            }

        ruleBlock(rules, orders)?.let { block ->
            if (!ORDERS_WRITE_DENIED.containsMatchIn(block)) {
                violations += FirestoreViolation(ORDERS_WRITE_NOT_DENIED, "$RULES_FILE → $orders")
            }
            // Decision D7: the browser must never enumerate `orders`. A bare
            // `allow read` grants both `get` AND `list` (queries/collection
            // reads), so it is as dangerous as an explicit `allow list: if true`.
            if (ORDERS_BROAD_READ.containsMatchIn(block) || !ORDERS_LIST_DENIED.containsMatchIn(block)) {
                violations += FirestoreViolation(ORDERS_LIST_NOT_DENIED, "$RULES_FILE → $orders")
            }
            // The confirmation page reads its own order by id — the single-document
            // read stays allowed (mirror of the denied listing).
            if (!ORDERS_GET_ALLOWED.containsMatchIn(block)) {
                violations += FirestoreViolation(ORDERS_GET_NOT_ALLOWED, "$RULES_FILE → $orders")
            }
        }

        ruleBlock(rules, contactMessages)?.let { block ->
            val create =
                CREATE_RULE
                    .find(block)
                    ?.groupValues
                    ?.get(1)
                    ?.trim()
                    .orEmpty()
            when {
                create.isEmpty() || create == "false" ->
                    violations +=
                        FirestoreViolation(
                            CONTACT_MESSAGES_CREATE_NOT_PUBLIC,
                            "$RULES_FILE → $contactMessages",
                        )

                !VALIDATION_CALL.containsMatchIn(create) ->
                    violations +=
                        FirestoreViolation(
                            MISSING_MESSAGE_VALIDATION,
                            "$RULES_FILE → $contactMessages",
                        )
            }
        }

        return violations
    }

    private fun indexesViolations(text: String): List<FirestoreViolation> {
        val parsed =
            parseJson(text)
                ?: return listOf(FirestoreViolation(INVALID_JSON, INDEXES_FILE))
        val entries =
            (parsed["indexes"] as? List<*>)
                ?.filterIsInstance<Map<*, *>>()
                .orEmpty()

        val violations = mutableListOf<FirestoreViolation>()

        val hasComposite =
            entries.any { entry ->
                entry["collectionGroup"] == orders &&
                    entry.fieldPaths().containsAll(firestore.compositeFields)
            }
        if (!hasComposite) {
            violations += FirestoreViolation(MISSING_COMPOSITE_INDEX, "$INDEXES_FILE → $orders")
        }

        val missingSearch =
            firestore.contactSearchFields.filterNot { field ->
                entries.any { entry ->
                    entry["collectionGroup"] == orders && field in entry.fieldPaths()
                }
            }
        if (missingSearch.isNotEmpty()) {
            violations +=
                FirestoreViolation(
                    MISSING_CONTACT_INDEX,
                    "$INDEXES_FILE → ${missingSearch.joinToString(", ")}",
                )
        }

        return violations
    }

    private fun leakedSecretViolations(files: List<File>): List<FirestoreViolation> =
        files.flatMap { file ->
            val text =
                try {
                    file.readText()
                } catch (_: Exception) {
                    return@flatMap emptyList()
                }
            firestore.secretPatterns
                .filter { text.contains(it) }
                .map { FirestoreViolation(LEAKED_SECRET, "${file.name} → $it") }
        }

    private fun parseJson(text: String): Map<*, *>? =
        try {
            @Suppress("UNCHECKED_CAST")
            MAPPER.readValue(text, Map::class.java) as Map<*, *>
        } catch (_: Exception) {
            null
        }

    private fun Map<*, *>.fieldPaths(): List<String> =
        (this["fields"] as? List<*>)
            ?.filterIsInstance<Map<*, *>>()
            ?.mapNotNull { it["fieldPath"] as? String }
            .orEmpty()

    /** The client modules that talk to Firestore (byte-identical copies included). */
    private fun clientCollectionsOf(projectDir: File): List<String> =
        firestore.clientModules
            .mapNotNull { projectDir.resolve(it).takeIf { file -> file.isFile } }
            .flatMap { source ->
                firestore.knownCollections
                    .filter { quoted(it).containsMatchIn(source.readText()) }
            }.distinct()
            .sorted()

    public companion object {
        public const val FIREBASE_JSON: String = "firebase.json"
        public const val RULES_FILE: String = "firestore.rules"
        public const val INDEXES_FILE: String = "firestore.indexes.json"

        public const val ORDERS: String = "orders"
        public const val CONTACT_MESSAGES: String = "contact_messages"

        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val MISSING_FIREBASE_CONFIG: String = "missing-firebase-config"
        public const val MISSING_RULES: String = "missing-firestore-rules"
        public const val MISSING_INDEXES: String = "missing-firestore-indexes"
        public const val MISSING_FIRESTORE_REFERENCE: String = "missing-firestore-reference"
        public const val INVALID_JSON: String = "invalid-json"
        public const val MISSING_COLLECTION_RULE: String = "missing-collection-rule"
        public const val ORDERS_WRITE_NOT_DENIED: String = "orders-write-not-denied"
        public const val ORDERS_LIST_NOT_DENIED: String = "orders-list-not-denied"
        public const val ORDERS_GET_NOT_ALLOWED: String = "orders-get-not-allowed"
        public const val CONTACT_MESSAGES_CREATE_NOT_PUBLIC: String = "contact-messages-create-not-public"
        public const val MISSING_MESSAGE_VALIDATION: String = "missing-message-validation"
        public const val MISSING_COMPOSITE_INDEX: String = "missing-composite-index"
        public const val MISSING_CONTACT_INDEX: String = "missing-contact-index"
        public const val LEAKED_SECRET: String = "leaked-secret"

        /**
         * The two collections the site's injected adapters write to: the order
         * store (`orders`) and the contact form (`contact_messages`).
         */
        public val KNOWN_COLLECTIONS: List<String> = listOf(ORDERS, CONTACT_MESSAGES)

        private val CLIENT_MODULES =
            listOf(
                "maquette/js/firebase-order-store.js",
                "jbake/assets/js/contact.js",
            )

        private val OBJECT_MATCH = Regex("""match\s+/([A-Za-z_][A-Za-z0-9_]*)/\{""")
        private const val ROOT_MATCH = "databases"

        private val COLLECTION_BLOCK = { collection: String ->
            Regex("""match\s+/${Regex.escape(collection)}/\{[^}]*\}""")
        }

        private val ORDERS_WRITE_DENIED = Regex("""allow\s+write\s*:\s*if\s+false\s*;""")

        /**
         * A bare `read` rule covers both `get` and `list` — it is the collection
         * enumeration D7 forbids, whatever literal the rule carries after it.
         */
        private val ORDERS_BROAD_READ = Regex("""allow\s+read\b""")

        /** Decision D7: `list` (queries/collection reads) is denied on `orders`. */
        private val ORDERS_LIST_DENIED = Regex("""allow\s+list\s*:\s*if\s+false\s*;""")

        /** The confirmation page still reads a single order by its known id. */
        private val ORDERS_GET_ALLOWED = Regex("""allow\s+get\s*:\s*if\s+true\s*;""")

        private val CREATE_RULE = Regex("""allow\s+create\s*:\s*(?:if\s+)?([^;]+);""")
        private val VALIDATION_CALL = Regex("""[A-Za-z_][A-Za-z0-9_]*\s*\(""")

        private val MAPPER = ObjectMapper()

        /** Collection names governed by a `match /<collection>/{id}` block. */
        public fun declaredCollections(rules: String): List<String> =
            OBJECT_MATCH
                .findAll(rules)
                .map { it.groupValues[1] }
                .filterNot { it == ROOT_MATCH }
                .distinct()
                .sorted()
                .toList()

        /** Collections a client module references by name (quoted literal). */
        public fun clientCollections(source: String): List<String> =
            KNOWN_COLLECTIONS
                .filter { quoted(it).containsMatchIn(source) }
                .sorted()

        /**
         * The `match /<collection>/{id} { … }` block, brace-matched so the checks
         * never read a sibling collection's rule.
         */
        public fun ruleBlock(
            rules: String,
            collection: String,
        ): String? {
            val matcher = COLLECTION_BLOCK(collection).find(rules) ?: return null
            val open = rules.indexOf('{', matcher.range.last)
            if (open < 0) {
                return null
            }
            var depth = 0
            for (index in open until rules.length) {
                when (rules[index]) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return rules.substring(matcher.range.first, index + 1)
                        }
                    }
                }
            }
            return rules.substring(matcher.range.first)
        }

        private fun quoted(collection: String): Regex = Regex("""['"]${Regex.escape(collection)}['"]""")
    }
}
