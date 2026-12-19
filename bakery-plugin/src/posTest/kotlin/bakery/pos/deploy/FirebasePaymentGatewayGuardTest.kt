package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FirebasePaymentGatewayGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria firebase payment gateway`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FirebasePaymentGatewayGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firebase payment gateway violations: ${result.missing}")
            .isTrue
    }

    @Test
    fun `verify reports the missing gateway module`() {
        val project = baseProject()
        File(project, "maquette/js/firebase-payment-gateway.js").delete()
        File(project, "jbake/assets/js/firebase-payment-gateway.js").delete()

        val result = FirebasePaymentGatewayGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-payment-gateway.js",
            "jbake/assets/js/firebase-payment-gateway.js",
        )
    }

    @Test
    fun `verify reports a publication copy that diverged from the prototype`() {
        val project = baseProject()
        File(project, "jbake/assets/js/firebase-payment-gateway.js").writeText("diverged")

        val result = FirebasePaymentGatewayGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "firebase-payment-gateway.js is not a byte-identical copy of the prototype",
        )
    }

    @Test
    fun `verify reports a gateway missing a port surface member`() {
        val project = baseProject()
        val truncated = "createFirebasePaymentGateway checkout toCallablePayload"
        File(project, "maquette/js/firebase-payment-gateway.js").writeText(truncated)
        File(project, "jbake/assets/js/firebase-payment-gateway.js").writeText(truncated)

        val result = FirebasePaymentGatewayGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-payment-gateway.js → missing CHECKOUT_CALLABLE",
        )
    }

    @Test
    fun `verify reports a gateway that does not target the checkout callable`() {
        val project = baseProject()
        val wrongCallable = FirebasePaymentGatewayGuard.PORT_SURFACE.joinToString(" ") + " payNow"
        File(project, "maquette/js/firebase-payment-gateway.js").writeText(wrongCallable)
        File(project, "jbake/assets/js/firebase-payment-gateway.js").writeText(wrongCallable)

        val result = FirebasePaymentGatewayGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-payment-gateway.js → missing checkout callable name",
        )
    }

    @Test
    fun `verify reports a committed project identity in the gateway`() {
        val project = baseProject()
        val leaked =
            FirebasePaymentGatewayGuard.PORT_SURFACE.joinToString(" ") +
                " " + FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE + " AIza"
        File(project, "maquette/js/firebase-payment-gateway.js").writeText(leaked)
        File(project, "jbake/assets/js/firebase-payment-gateway.js").writeText(leaked)

        val result = FirebasePaymentGatewayGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-payment-gateway.js → leaked AIza",
        )
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-project-${System.nanoTime()}")

        val result = FirebasePaymentGatewayGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(FirebasePaymentGatewayGuard.MISSING_PROJECT_DIRECTORY)
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-payment-gateway-test-${System.nanoTime()}")
        val body =
            FirebasePaymentGatewayGuard.PORT_SURFACE.joinToString(" ") +
                " " + FirebasePaymentGatewayGuard.CHECKOUT_CALLABLE

        File(dir, "maquette/js/firebase-payment-gateway.js").also { it.parentFile.mkdirs() }.writeText(body)
        File(dir, "jbake/assets/js/firebase-payment-gateway.js").also { it.parentFile.mkdirs() }.writeText(body)

        return dir
    }
}
