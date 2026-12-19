package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FirebaseOrderStoreGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria firebase order store`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FirebaseOrderStoreGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firebase order store violations: ${result.missing}")
            .isTrue
    }

    @Test
    fun `verify reports the missing adapter module`() {
        val project = baseProject()
        File(project, "maquette/js/firebase-order-store.js").delete()
        File(project, "jbake/assets/js/firebase-order-store.js").delete()

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-order-store.js",
            "jbake/assets/js/firebase-order-store.js",
        )
    }

    @Test
    fun `verify reports a publication copy that diverged from the prototype`() {
        val project = baseProject()
        File(project, "jbake/assets/js/firebase-order-store.js").writeText("diverged")

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "firebase-order-store.js is not a byte-identical copy of the prototype",
        )
    }

    @Test
    fun `verify reports an adapter missing a port surface member`() {
        val project = baseProject()
        val truncated = "createFirebaseOrderStore loadOrders saveOrder findOrder"
        File(project, "maquette/js/firebase-order-store.js").writeText(truncated)
        File(project, "jbake/assets/js/firebase-order-store.js").writeText(truncated)

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-order-store.js → missing findByContact",
        )
    }

    @Test
    fun `verify reports a committed project identity in the adapter`() {
        val project = baseProject()
        val leaked = validAdapter() + " AIza"
        File(project, "maquette/js/firebase-order-store.js").writeText(leaked)
        File(project, "jbake/assets/js/firebase-order-store.js").writeText(leaked)

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-order-store.js → leaked AIza",
        )
    }

    @Test
    fun `verify reports an adapter that still writes orders from the client`() {
        val project = baseProject()
        val writing = validAdapter() + " firestore.setDoc(firestore.doc(ref, id), document);"
        File(project, "maquette/js/firebase-order-store.js").writeText(writing)
        File(project, "jbake/assets/js/firebase-order-store.js").writeText(writing)

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-order-store.js → ${FirebaseOrderStoreGuard.CLIENT_WRITE_VIOLATION}",
        )
    }

    @Test
    fun `verify reports an adapter that still lists the orders collection`() {
        listOf("getDocs", "query", "where").forEach { operation ->
            val project = baseProject()
            val listing = validAdapter() + " firestore.$operation(collectionRef);"
            File(project, "maquette/js/firebase-order-store.js").writeText(listing)
            File(project, "jbake/assets/js/firebase-order-store.js").writeText(listing)

            val result = FirebaseOrderStoreGuard().verify(project)

            assertThat(result.isSuccess)
                .withFailMessage("A $operation call on orders must be reported")
                .isFalse
            assertThat(result.missing).contains(
                "maquette/js/firebase-order-store.js → ${FirebaseOrderStoreGuard.COLLECTION_LISTING_VIOLATION}",
            )
        }
    }

    @Test
    fun `verify accepts the single-document read and the local fallback`() {
        val project = baseProject()

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess)
            .withFailMessage("A graceful adapter must pass: ${result.missing}")
            .isTrue
    }

    @Test
    fun `verify reports an adapter that dropped the local fallback`() {
        val project = baseProject()
        val body = FirebaseOrderStoreGuard.PORT_SURFACE.joinToString(" ") + " firestore.getDoc(docRef)"
        File(project, "maquette/js/firebase-order-store.js").writeText(body)
        File(project, "jbake/assets/js/firebase-order-store.js").writeText(body)

        val result = FirebaseOrderStoreGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            "maquette/js/firebase-order-store.js → missing fallback",
        )
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-project-${System.nanoTime()}")

        val result = FirebaseOrderStoreGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(FirebaseOrderStoreGuard.MISSING_PROJECT_DIRECTORY)
    }

    // --- fixtures ---------------------------------------------------------

    /**
     * A minimal adapter satisfying every contract: the port surface, the
     * single-document read and the injected local fallback — no denied call.
     */
    private fun validAdapter(): String =
        FirebaseOrderStoreGuard.PORT_SURFACE.joinToString(" ") +
            " firestore.getDoc(firestore.doc(collectionRef, id));" +
            " fallback.findByContact(contact);"

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-order-store-test-${System.nanoTime()}")
        val body = validAdapter()

        File(dir, "maquette/js/firebase-order-store.js").also { it.parentFile.mkdirs() }.writeText(body)
        File(dir, "jbake/assets/js/firebase-order-store.js").also { it.parentFile.mkdirs() }.writeText(body)

        return dir
    }
}
