package bakery.pos.deploy

import java.io.File

public data class FirebaseOrderStoreReport(
    val missing: List<String>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the Firestore order-store adapter (EPIC T-PAYMENT, US-1 BS-2 + US-6b).
 *
 * `firebase-order-store.js` is the real adapter of the `TALARIA.DB` order
 * surface (`loadOrders`/`saveOrder`/`findOrder`/`findByContact`) on top of the
 * Firestore `orders` collection. `maquette/` is the development source and
 * `jbake/assets/js/` the byte-identical publication copy — this guard locks the
 * module in place, its `TALARIA.DB` surface and the documented collection name,
 * and keeps the "no committed project identity" rule enforceable on the new file.
 *
 * US-6b aligns the adapter with the **hardened** rules (US-2b): `orders` permits
 * the single-document read by known id only — collection listings and client
 * writes are denied (D6/D7). An adapter that still issues a listing (a
 * collection read or a `where` query) or a client write on `orders` would fail
 * with `permission-denied` at run time instead of degrading gracefully, so this
 * guard forbids those call sites and requires the local fallback the adapter
 * delegates them to. The adapter may still read one order by id.
 *
 * A silently dropped adapter, a diverging copy, a leaked API key, a denied
 * Firestore operation or a missing local fallback fails the build instead of
 * shipping a store that cannot read back a paid order or crashes on `suivi`.
 */
public class FirebaseOrderStoreGuard {
    public fun verify(projectDir: File): FirebaseOrderStoreReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return FirebaseOrderStoreReport(listOf(MISSING_PROJECT_DIRECTORY))
        }

        val prototype = projectDir.resolve("maquette/js/$MODULE")
        val asset = projectDir.resolve("jbake/assets/js/$MODULE")

        val missing =
            buildList {
                if (!prototype.exists()) {
                    add("maquette/js/$MODULE")
                }
                if (!asset.exists()) {
                    add("jbake/assets/js/$MODULE")
                }
                if (prototype.exists() && asset.exists() && prototype.readText() != asset.readText()) {
                    add("$MODULE is not a byte-identical copy of the prototype")
                }
                if (prototype.exists()) {
                    val source = prototype.readText()
                    PORT_SURFACE
                        .filterNot { source.contains(it) }
                        .forEach { add("maquette/js/$MODULE → missing $it") }
                    REQUIRED_FRAGMENTS
                        .filterNot { source.contains(it) }
                        .forEach { add("maquette/js/$MODULE → missing $it") }
                    if (ORDERS_CLIENT_WRITE.containsMatchIn(source)) {
                        add("maquette/js/$MODULE → $CLIENT_WRITE_VIOLATION")
                    }
                    if (ORDERS_COLLECTION_LISTING.containsMatchIn(source)) {
                        add("maquette/js/$MODULE → $COLLECTION_LISTING_VIOLATION")
                    }
                    SECRET_PATTERNS
                        .filter { source.contains(it) }
                        .forEach { add("maquette/js/$MODULE → leaked $it") }
                }
            }

        return FirebaseOrderStoreReport(missing)
    }

    public companion object {
        public const val MODULE: String = "firebase-order-store.js"
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val ORDERS_COLLECTION: String = "orders"
        public const val CLIENT_WRITE_VIOLATION: String = "orders-client-write-denied"
        public const val COLLECTION_LISTING_VIOLATION: String = "orders-collection-listing-denied"

        /** The `TALARIA.DB` surface the adapter must expose, plus its factory. */
        public val PORT_SURFACE: List<String> =
            listOf(
                "createFirebaseOrderStore",
                "loadOrders",
                "saveOrder",
                "findOrder",
                "findByContact",
            )

        /**
         * US-6b — the adapter must keep the single-document read and delegate the
         * operations the hardened rules deny to an injected **local fallback**:
         * `orders` is Functions-only for writes (D6) and forbids collection
         * listings (D7). Without the fallback the denied surface would throw
         * `permission-denied` instead of degrading gracefully.
         */
        public val REQUIRED_FRAGMENTS: List<String> =
            listOf(
                "fallback",
                "firestore.getDoc(",
            )

        /**
         * D6 — the server is the only writer of `orders` (`allow write: if false`).
         * A client `setDoc`/`addDoc` **call** on the collection is refused in
         * production. The regex requires the opening parenthesis so the
         * `typeof firestore.setDoc === 'function'` capability probe is not a
         * false positive.
         */
        private val ORDERS_CLIENT_WRITE =
            Regex("""firestore\s*\.\s*(?:setDoc|addDoc)\s*\(""")

        /**
         * D7 — a browser must never enumerate `orders` (`allow list: if false`).
         * A collection read or a `where` query **call** is refused in production.
         * The single-document `firestore.getDoc(` read stays allowed.
         */
        private val ORDERS_COLLECTION_LISTING =
            Regex("""firestore\s*\.\s*(?:getDocs|query|where)\s*\(""")

        private val SECRET_PATTERNS = listOf("AIza", "firebaseapp.com")
    }
}
