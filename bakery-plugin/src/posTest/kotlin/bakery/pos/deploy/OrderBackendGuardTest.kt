package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class OrderBackendGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria order backend`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = OrderBackendGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Order backend violations: ${result.missing}")
            .isTrue
    }

    @Test
    fun `verify reports the missing db module`() {
        val project = baseProject()
        File(project, "maquette/js/db.js").delete()
        File(project, "jbake/assets/js/db.js").delete()

        val result = OrderBackendGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/db.js",
            "jbake/assets/js/db.js",
        )
    }

    @Test
    fun `verify reports a publication copy that diverged from the prototype`() {
        val project = baseProject()
        File(project, "jbake/assets/js/db.js").writeText("diverged")

        val result = OrderBackendGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "db.js is not a byte-identical copy of the prototype",
        )
    }

    @Test
    fun `verify reports a db that kept the order surface on localStorage only`() {
        val project = baseProject()
        val stub = "loadOrders saveOrder findOrder findByContact loadCart saveCart"
        File(project, "maquette/js/db.js").writeText(stub)
        File(project, "jbake/assets/js/db.js").writeText(stub)

        val result = OrderBackendGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/db.js → missing ${OrderBackendGuard.FIREBASE_STORE}",
            "maquette/js/db.js → missing selectOrderBackend",
            "maquette/js/db.js → missing createLocalOrderBackend",
            "maquette/js/db.js → ${OrderBackendGuard.EAGER_SELECTION}",
        )
    }

    @Test
    fun `verify reports an eager backend selection`() {
        val project = baseProject()
        val eager =
            "loadOrders saveOrder findOrder findByContact loadCart saveCart " +
                "FirebaseOrderStore selectOrderBackend createLocalOrderBackend"
        File(project, "maquette/js/db.js").writeText(eager)
        File(project, "jbake/assets/js/db.js").writeText(eager)

        val result = OrderBackendGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/db.js → ${OrderBackendGuard.EAGER_SELECTION}",
        )
    }

    @Test
    fun `verify reports a bootstrap that does not expose the Firestore read API`() {
        val project = baseProject()
        File(project, "maquette/js/firebase-app.js").writeText("// no read api")

        val result = OrderBackendGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-app.js → missing firestore:",
            "maquette/js/firebase-app.js → missing getDocs",
            "maquette/js/firebase-app.js → missing getDoc",
        )
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-order-${System.nanoTime()}")

        val result = OrderBackendGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(OrderBackendGuard.MISSING_PROJECT_DIRECTORY)
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-order-backend-test-${System.nanoTime()}")
        val body =
            "loadOrders saveOrder findOrder findByContact loadCart saveCart " +
                "FirebaseOrderStore selectOrderBackend createLocalOrderBackend orderBackend()"

        File(dir, "maquette/js/db.js").also { it.parentFile.mkdirs() }.writeText(body)
        File(dir, "jbake/assets/js/db.js").also { it.parentFile.mkdirs() }.writeText(body)
        File(dir, "maquette/js/firebase-app.js")
            .also { it.parentFile.mkdirs() }
            .writeText("firestore: getDocs getDoc")

        return dir
    }
}
