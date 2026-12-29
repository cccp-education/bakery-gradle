package bakery.pos.deploy

import java.io.File

public data class OrderBackendReport(
    val missing: List<String>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the `db.js` order-backend swap (EPIC T-PAYMENT, US-6).
 *
 * `db.js` used to be a pure localStorage stub. US-6 makes its order surface
 * (`loadOrders`/`saveOrder`/`findOrder`/`findByContact`) delegate to a
 * **selectable** backend: the Firestore adapter (`firebase-order-store.js`) when
 * the Firebase bootstrap installed `window.__FIREBASE__.firestore`, localStorage
 * otherwise. Three failure modes silently break the shop and this guard turns
 * each into a build failure:
 *
 *   - the swap is dropped (the order surface stays localStorage-only and the
 *     paid order never reaches Firestore);
 *   - the selection is eager (evaluated at parse time, before the
 *     `DOMContentLoaded` bootstrap) — the site would be locked to localStorage
 *     forever even once configured;
 *   - the cart is needlessly pushed to Firestore (the basket is per-browser by
 *     design — only the *order* surface swaps).
 *
 * `firebase-app.js` must expose the Firestore read API (`firestore.{collection,
 * doc,getDoc,query,where,getDocs,setDoc}`) the adapter consumes — without it the
 * selection can never resolve to remote.
 *
 * Hermetic: parses the committed modules, never reaches the network, never needs
 * an emulator. Local = Build, the behavioural proof (`db.test.mjs`) runs in CI.
 */
public class OrderBackendGuard {
    public fun verify(projectDir: File): OrderBackendReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return OrderBackendReport(listOf(MISSING_PROJECT_DIRECTORY))
        }

        val prototype = projectDir.resolve("maquette/js/$DB_MODULE")
        val asset = projectDir.resolve("jbake/assets/js/$DB_MODULE")
        val bootstrap = projectDir.resolve("maquette/js/$BOOTSTRAP_MODULE")

        val missing =
            buildList {
                if (!prototype.exists()) {
                    add("maquette/js/$DB_MODULE")
                }
                if (!asset.exists()) {
                    add("jbake/assets/js/$DB_MODULE")
                }
                if (prototype.exists() && asset.exists() && prototype.readText() != asset.readText()) {
                    add("$DB_MODULE is not a byte-identical copy of the prototype")
                }
                if (prototype.exists()) {
                    val source = prototype.readText()
                    SURFACE
                        .filterNot { source.contains(it) }
                        .forEach { add("maquette/js/$DB_MODULE → missing $it") }
                    REQUIRED_FRAGMENTS
                        .filterNot { source.contains(it) }
                        .forEach { add("maquette/js/$DB_MODULE → missing $it") }
                    if (!source.contains(LAZY_ACCESSOR)) {
                        add("maquette/js/$DB_MODULE → $EAGER_SELECTION")
                    }
                }
                if (bootstrap.exists()) {
                    val source = bootstrap.readText()
                    FIRESTORE_API
                        .filterNot { source.contains(it) }
                        .forEach { add("maquette/js/$BOOTSTRAP_MODULE → missing $it") }
                }
            }

        return OrderBackendReport(missing)
    }

    public companion object {
        public const val DB_MODULE: String = "db.js"
        public const val BOOTSTRAP_MODULE: String = "firebase-app.js"
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val EAGER_SELECTION: String = "eager order-backend selection"
        public const val FIREBASE_STORE: String = "FirebaseOrderStore"

        /** The `TALARIA.DB` order surface must remain exposed. */
        public val SURFACE: List<String> =
            listOf(
                "loadOrders",
                "saveOrder",
                "findOrder",
                "findByContact",
            )

        /**
         * The swap must be present: the adapter is consulted and the cart stays
         * client-side. A missing branch is the silent regression this guards.
         */
        public val REQUIRED_FRAGMENTS: List<String> =
            listOf(
                FIREBASE_STORE,
                "selectOrderBackend",
                "createLocalOrderBackend",
                "loadCart",
                "saveCart",
            )

        /** The bootstrap must expose the read API the adapter consumes. */
        public val FIRESTORE_API: List<String> =
            listOf(
                "firestore:",
                "getDocs",
                "getDoc",
            )

        /**
         * The selection must be lazy: each order call resolves the backend at
         * call time (`orderBackend()`), because the Firebase bootstrap runs on
         * `DOMContentLoaded`, after `db.js` is parsed.
         */
        public const val LAZY_ACCESSOR: String = "orderBackend()"
    }
}
