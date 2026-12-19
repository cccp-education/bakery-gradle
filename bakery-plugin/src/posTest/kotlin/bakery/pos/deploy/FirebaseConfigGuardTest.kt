package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FirebaseConfigGuardTest {
    @Test
    fun `guard declares the injected local config file name`() {
        val guard = FirebaseConfigGuard()

        assertThat(guard.localConfigFile()).isEqualTo("assets/js/firebase-config.local.js")
    }

    @Test
    fun `verify passes when the bootstrap is wired and no secret is committed`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n  project:\n    projectId: \"YOUR_FIREBASE_PROJECT_ID\"\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `verify reports the missing bootstrap module`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            MissingFirebaseAsset(FirebaseConfigGuard.BOOTSTRAP_MODULE),
        )
    }

    @Test
    fun `verify reports the missing local injection module`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            MissingFirebaseAsset(FirebaseConfigGuard.LOCAL_CONFIG_MODULE),
        )
    }

    @Test
    fun `verify reports the missing footer wiring`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to "<div id=\"site-footer\"></div>",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            MissingFirebaseAsset(FirebaseConfigGuard.FOOTER_LOCAL_MODULE),
            MissingFirebaseAsset(FirebaseConfigGuard.FOOTER_CONFIG_MODULE),
            MissingFirebaseAsset(FirebaseConfigGuard.FOOTER_BOOTSTRAP_MODULE),
        )
    }

    @Test
    fun `verify reports a committed API key literal`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "var key = 'AIzaSyLeakedKey0000000000000000000000';",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.leakedSecrets)
            .containsExactly(LeakedFirebaseSecret("assets/js/firebase-config.js", "AIza"))
    }

    @Test
    fun `verify reports a committed auth domain literal`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "var config = { authDomain: 'talaria-school.firebaseapp.com' };",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.leakedSecrets)
            .containsExactly(LeakedFirebaseSecret("assets/js/firebase-config.js", "firebaseapp.com"))
    }

    @Test
    fun `verify reports a committed secret left in the injection module`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to
                    "window.__FIREBASE_CONFIG__ = { apiKey: 'AIzaSyLeaked0000000000000000000000' };",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.leakedSecrets)
            .containsExactly(LeakedFirebaseSecret("assets/js/firebase-config.local.js", "AIza"))
    }

    @Test
    fun `verify ignores hidden entries and build output`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "firebase:\n",
                "jbake/.git/config" to "AIzaSyLeaked",
                "jbake/build/generated.js" to "authDomain: 'x.firebaseapp.com'",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `verify reports the missing example injection surface`() {
        val project =
            projectWith(
                "jbake/templates/footer.thyme" to
                    """<script th:src="'js/firebase-config.local.js'"></script>""" +
                    """<script th:src="'js/firebase-config.js'"></script>""" +
                    """<script th:src="'js/firebase-app.js'"></script>""",
                "jbake/assets/js/firebase-config.local.js" to "window.__FIREBASE_CONFIG__ = null;",
                "jbake/assets/js/firebase-config.js" to "function resolveGlobal() { return null; }",
                "jbake/assets/js/firebase-app.js" to "function installFirebase() { return null; }",
                "site.yml.example" to "bake:\n  srcPath: jbake\n",
            )

        val result = FirebaseConfigGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            MissingFirebaseAsset(FirebaseConfigGuard.EXAMPLE_SURFACE),
        )
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-project-${System.nanoTime()}")

        val result = FirebaseConfigGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(
            MissingFirebaseAsset(FirebaseConfigGuard.MISSING_PROJECT_DIRECTORY),
        )
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria project`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FirebaseConfigGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firebase config plumbing incomplete: ${result.missing} ${result.leakedSecrets}")
            .isTrue
    }

    private fun projectWith(vararg files: Pair<String, String>): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-firebase-test-${System.nanoTime()}")
        files.forEach { (path, content) ->
            val file = File(dir, path)
            file.parentFile.mkdirs()
            file.writeText(content)
        }
        return dir
    }
}
