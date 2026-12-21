package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class CheckoutFunctionGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria checkout function`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = CheckoutFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Checkout function violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing canonical catalogue module`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.CATALOG_MODULE).delete()

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_CATALOG)
    }

    @Test
    fun `verify reports a missing function entry point`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.ENTRY_POINT).delete()

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_ENTRY_POINT)
    }

    @Test
    fun `verify reports a missing functions package manifest`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.PACKAGE_JSON).delete()

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_PACKAGE)
    }

    @Test
    fun `verify reports a catalogue module without the price authority`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.CATALOG_MODULE)
            .writeText(catalog().replace("PRICE_PER_MODULE", "PRICE_UNKNOWN"))

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.PRICE_NOT_AUTHORITATIVE)
    }

    @Test
    fun `verify reports an entry point that does not register the checkout callable`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("'checkout'", "'unrelated'"))

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.CALLABLE_NOT_REGISTERED)
    }

    @Test
    fun `verify reports an entry point that does not persist a PAID order`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("orders", "unrelated"))

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.ORDERS_NOT_PERSISTED)
    }

    @Test
    fun `verify reports a firebase configuration that does not declare the functions`() {
        val project = baseProject()
        File(project, "firebase.json").writeText("""{ "firestore": { "rules": "firestore.rules" } }""")

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_FUNCTIONS_REFERENCE)
    }

    @Test
    fun `verify reports a wrong functions runtime`() {
        val project = baseProject()
        File(project, "firebase.json").writeText(
            """{ "firestore": { "rules": "firestore.rules" }, "functions": { "source": "functions", "runtime": "nodejs18" } }""",
        )

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.WRONG_RUNTIME)
    }

    @Test
    fun `verify reports a committed service account secret`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.CATALOG_MODULE)
            .writeText(catalog() + "\n// \"private_key\": \"-----BEGIN PRIVATE KEY-----\"\n")

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.LEAKED_SECRET)
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-checkout-${System.nanoTime()}")

        val result = CheckoutFunctionGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `verify reports a missing payment confirmation module`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.PAYMENT_MODULE).delete()

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.MISSING_PAYMENT_MODULE)
    }

    @Test
    fun `verify reports a payment module that does not fail closed`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.PAYMENT_MODULE)
            .writeText(payment().replace("verifyPaymentWithProvider", "noop"))

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.PAYMENT_NOT_FAIL_CLOSED)
    }

    @Test
    fun `verify reports an entry point that writes without verifying the payment`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("handlePaymentEvent", "noop"))

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.PAYMENT_NOT_FAIL_CLOSED)
    }

    @Test
    fun `verify reports a callable that mints a PAID order itself`() {
        val project = baseProject()
        File(project, CheckoutFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint() + "\n// const paid = applyPayment(pending, payment);")

        val result = CheckoutFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(CheckoutFunctionGuard.PAYMENT_APPLIED_IN_CALLABLE)
    }

    @Test
    fun `the canonical catalogue exposes the price primitives the entry point consumes`() {
        assertThat(CheckoutFunctionGuard.FUNCTION_SURFACE).contains(
            "PRICE_PER_MODULE",
            "MODULES_PER_FORMATION",
            "STATUS_PENDING",
            "createOrderFromRequest",
            "applyPayment",
        )
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-checkout-test-${System.nanoTime()}")
        File(dir, CheckoutFunctionGuard.CATALOG_MODULE).also { it.parentFile.mkdirs() }.writeText(catalog())
        File(dir, CheckoutFunctionGuard.PAYMENT_MODULE).writeText(payment())
        File(dir, CheckoutFunctionGuard.ENTRY_POINT).writeText(entryPoint())
        File(dir, CheckoutFunctionGuard.PACKAGE_JSON).writeText(packageManifest())
        File(dir, "firebase.json").writeText(
            """{ "firestore": { "rules": "firestore.rules" }, "functions": { "source": "functions", "runtime": "nodejs20" } }""",
        )
        return dir
    }

    private fun catalog(): String =
        """
        const PRICE_PER_MODULE = 60;
        const MODULES_PER_FORMATION = 7;
        const BLOC_PRICE = PRICE_PER_MODULE * MODULES_PER_FORMATION;
        const STATUS_PENDING = 'PENDING';
        function createOrderFromRequest(request) { return { total: BLOC_PRICE, status: STATUS_PENDING }; }
        function applyPayment(order, payment) { return { ...order, status: 'PAYE', payment }; }
        module.exports = { PRICE_PER_MODULE, MODULES_PER_FORMATION, STATUS_PENDING, createOrderFromRequest, applyPayment };
        """.trimIndent()

    private fun payment(): String =
        """
        function assertPaymentConfirmed(payment, expectedAmount) { return payment; }
        async function verifyPaymentWithProvider(sessionId, expectedAmount, provider) { return payment; }
        module.exports = { assertPaymentConfirmed, verifyPaymentWithProvider };
        """.trimIndent()

    private fun entryPoint(): String =
        """
        const { onCall, onRequest } = require('firebase-functions/v2/https');
        const { createOrderFromRequest } = require('./lib/checkout');
        const { handlePaymentEvent } = require('./lib/webhook');
        const CHECKOUT_CALLABLE = 'checkout';
        exports[CHECKOUT_CALLABLE] = onCall({ region: 'europe-west1' }, async (request) => {
          const pending = createOrderFromRequest(request.data);
          const order = Object.assign({}, pending, { paymentSessionId: 'cs_test' });
          await db.collection('orders').doc(order.id).set(order);
          return order;
        });
        exports['stripeWebhook'] = onRequest({ region: 'europe-west1' }, async (request, response) => {
          const result = await handlePaymentEvent({ event: request.body, provider: null, orders: null, processedEvents: null });
          response.status(200).json(result);
        });
        """.trimIndent()


    private fun packageManifest(): String = """{ "name": "talaria-functions", "main": "index.js", "engines": { "node": "20" } }"""
}
