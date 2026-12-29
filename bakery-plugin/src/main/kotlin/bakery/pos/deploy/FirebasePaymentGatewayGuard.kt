package bakery.pos.deploy

import java.io.File

public data class FirebasePaymentGatewayReport(
    val missing: List<String>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the Firebase checkout gateway adapter (EPIC T-PAYMENT, US-1 BS-3).
 *
 * `firebase-payment-gateway.js` is the client adapter that turns the checkout
 * page's local order into the Firebase **callable** `checkout` request. The
 * Kotlin `bakery.pos.orders.PaymentGateway` port is the mock-side contract; on the
 * web, decision D6 makes the server the price authority, so the adapter sends
 * only *what* is bought (`items`) and *who* buys it (`contact`).
 *
 * `maquette/` is the development source and `jbake/assets/js/` the
 * byte-identical publication copy — this guard locks the module in place, its
 * port surface, the callable name and the "no committed project identity" rule.
 *
 * A silently dropped gateway, a diverging copy or a leaked API key fails the
 * build instead of shipping a checkout the customer cannot pay with.
 */
public class FirebasePaymentGatewayGuard {
    public fun verify(projectDir: File): FirebasePaymentGatewayReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return FirebasePaymentGatewayReport(listOf(MISSING_PROJECT_DIRECTORY))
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
                    if (!source.contains(CALLABLE_NAME_PATTERN)) {
                        add("maquette/js/$MODULE → missing $CALLABLE_MISSING")
                    }
                    SECRET_PATTERNS
                        .filter { source.contains(it) }
                        .forEach { add("maquette/js/$MODULE → leaked $it") }
                }
            }

        return FirebasePaymentGatewayReport(missing)
    }

    public companion object {
        public const val MODULE: String = "firebase-payment-gateway.js"
        public const val MISSING_PROJECT_DIRECTORY: String = "<project-directory-missing>"
        public const val CHECKOUT_CALLABLE: String = "checkout"

        /** The port surface the gateway must expose, plus its factory. */
        public val PORT_SURFACE: List<String> =
            listOf(
                "createFirebasePaymentGateway",
                "toCallablePayload",
                "CHECKOUT_CALLABLE",
                "checkout",
            )

        private const val CALLABLE_MISSING = "checkout callable name"

        /** The module must reference the literal callable name it invokes. */
        private val CALLABLE_NAME_PATTERN = Regex("""'$CHECKOUT_CALLABLE'""")

        private val SECRET_PATTERNS = listOf("AIza", "firebaseapp.com")
    }
}
