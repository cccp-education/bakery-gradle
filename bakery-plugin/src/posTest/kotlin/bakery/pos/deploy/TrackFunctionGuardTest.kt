package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class TrackFunctionGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria suivi function`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = TrackFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Track function violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing tracking module`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.TRACK_MODULE).delete()

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.MISSING_TRACK_MODULE)
    }

    @Test
    fun `verify reports a missing function entry point`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.ENTRY_POINT).delete()

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.MISSING_ENTRY_POINT)
    }

    @Test
    fun `verify reports a tracking module without the query surface`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.TRACK_MODULE)
            .writeText(track().replace("trackOrders", "unrelated"))

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.TRACK_SURFACE_INCOMPLETE)
    }

    @Test
    fun `verify reports an entry point that does not register the suivi callable`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("'suivi'", "'unrelated'"))

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.CALLABLE_NOT_REGISTERED)
    }

    @Test
    fun `verify reports an entry point that does not read the orders collection`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("orders", "unrelated"))

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.ORDERS_NOT_READ)
    }

    @Test
    fun `verify reports a wrong functions runtime`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.FIREBASE_JSON).writeText(
            """{ "functions": { "source": "functions", "runtime": "nodejs18" } }""",
        )

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.WRONG_RUNTIME)
    }

    @Test
    fun `verify reports a committed service account secret`() {
        val project = baseProject()
        File(project, TrackFunctionGuard.TRACK_MODULE)
            .writeText(track() + "\n// \"private_key\": \"-----BEGIN PRIVATE KEY-----\"\n")

        val result = TrackFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.LEAKED_SECRET)
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-track-${System.nanoTime()}")

        val result = TrackFunctionGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(TrackFunctionGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `the tracking module exposes the primitives the entry point consumes`() {
        assertThat(TrackFunctionGuard.TRACK_SURFACE).contains(
            "trackOrders",
            "mergeUnique",
        )
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-track-test-${System.nanoTime()}")
        File(dir, TrackFunctionGuard.TRACK_MODULE).also { it.parentFile.mkdirs() }.writeText(track())
        File(dir, TrackFunctionGuard.ENTRY_POINT).writeText(entryPoint())
        File(dir, TrackFunctionGuard.FIREBASE_JSON).writeText(
            """{ "functions": { "source": "functions", "runtime": "nodejs20" } }""",
        )
        return dir
    }

    private fun track(): String =
        """
        function mergeUnique(groups) { return groups; }
        function trackOrders(orders, query) { return { orders: mergeUnique([]) }; }
        module.exports = { trackOrders, mergeUnique };
        """.trimIndent()

    private fun entryPoint(): String =
        """
        const { onCall } = require('firebase-functions/v2/https');
        const { trackOrders } = require('./lib/track');
        const SUIVI_CALLABLE = 'suivi';
        exports[SUIVI_CALLABLE] = onCall(async (request) => {
          const snapshot = await db.collection('orders').get();
          return trackOrders(snapshot.docs.map((doc) => doc.data()), request.data);
        });
        """.trimIndent()
}
