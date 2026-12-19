package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

data class MissingFirebaseAsset(
    val asset: String,
)

data class LeakedFirebaseSecret(
    val file: String,
    val pattern: String,
)

data class FirebaseConfigReport(
    val missing: List<MissingFirebaseAsset>,
    val leakedSecrets: List<LeakedFirebaseSecret>,
) {
    val isSuccess: Boolean get() = missing.isEmpty() && leakedSecrets.isEmpty()
}

/**
 * Guards the Firebase connection plumbing (EPIC T-PAYMENT, US-1 BS-1).
 *
 * The site's Firestore branch already lives in `contact.js` (it polls
 * `window.__FIREBASE__`), but until now nothing installed that global. This guard
 * locks the bootstrap in place and — more importantly — keeps the project's
 * "no committed secret" rule enforceable:
 *
 *   - `footer.thyme` must load `firebase-config.local.js` (the injection surface),
 *     then `firebase-config.js`, then `firebase-app.js`;
 *   - the three modules must exist under `jbake/assets/js/`;
 *   - the committed `firebase-config.local.js` is a **null placeholder** — no real
 *     API key (`AIza`) or auth domain (`firebaseapp.com`) may appear in any
 *     committed source. CI overwrites the placeholder with the real web config at
 *     publish time (it is public by design, but the project never commits it);
 *   - `site.yml.example` must document the `firebase:` injection surface so a
 *     fresh clone knows where to plug the config.
 *
 * A silently dropped bootstrap or a committed key fails the build instead of
 * shipping a degraded (or leaked) site.
 */
class FirebaseConfigGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val firebase = spec.firebase

    fun localConfigFile(): String = firebase.localConfigFile

    fun verify(projectDir: File): FirebaseConfigReport {
        if (!projectDir.exists() || !projectDir.isDirectory) {
            return FirebaseConfigReport(
                missing = listOf(MissingFirebaseAsset(MISSING_PROJECT_DIRECTORY)),
                leakedSecrets = emptyList(),
            )
        }

        val jbake = projectDir.resolve("jbake")
        val footer = jbake.resolve(firebase.footerTemplate)
        val configModule = jbake.resolve(firebase.configModule)
        val bootstrapModule = jbake.resolve(firebase.bootstrapModule)
        val localConfigFile = jbake.resolve(firebase.localConfigFile)
        val example = projectDir.resolve(firebase.exampleFile)

        val missing =
            buildList {
                if (!configModule.exists()) {
                    add(MissingFirebaseAsset(CONFIG_MODULE))
                }
                if (!bootstrapModule.exists()) {
                    add(MissingFirebaseAsset(BOOTSTRAP_MODULE))
                }
                if (!localConfigFile.exists()) {
                    add(MissingFirebaseAsset(LOCAL_CONFIG_MODULE))
                }
                if (!footer.contains(firebase.footerLocalFragment)) {
                    add(MissingFirebaseAsset("${firebase.footerTemplate} → ${firebase.footerLocalFragment}"))
                }
                if (!footer.contains(firebase.footerConfigFragment)) {
                    add(MissingFirebaseAsset("${firebase.footerTemplate} → ${firebase.footerConfigFragment}"))
                }
                if (!footer.contains(firebase.footerBootstrapFragment)) {
                    add(MissingFirebaseAsset("${firebase.footerTemplate} → ${firebase.footerBootstrapFragment}"))
                }
                if (!example.contains(firebase.exampleSurface)) {
                    add(MissingFirebaseAsset("${firebase.exampleFile} → ${firebase.exampleSurface}"))
                }
            }

        return FirebaseConfigReport(missing = missing, leakedSecrets = leaksIn(jbake))
    }

    private fun leaksIn(jbake: File): List<LeakedFirebaseSecret> {
        if (!jbake.exists() || !jbake.isDirectory) {
            return emptyList()
        }
        return jbake
            .walkTopDown()
            .filter { it.isFile }
            .filterNot { it.isHiddenOrBuild(jbake) }
            .flatMap { file -> leaksOf(file, jbake) }
            .sortedWith(compareBy({ it.file }, { it.pattern }))
            .toList()
    }

    private fun leaksOf(
        file: File,
        jbake: File,
    ): List<LeakedFirebaseSecret> {
        val text =
            try {
                file.readText()
            } catch (_: Exception) {
                return emptyList()
            }
        val relativePath =
            jbake
                .toPath()
                .relativize(file.toPath())
                .toString()
                .replace('\\', '/')
        return firebase.secretPatterns
            .filter { text.contains(it) }
            .map { LeakedFirebaseSecret(relativePath, it) }
    }

    private fun File.isHiddenOrBuild(root: File): Boolean =
        root
            .toPath()
            .relativize(toPath())
            .map { it.toString() }
            .any { it.startsWith(".") || it == BUILD_DIRECTORY }

    private fun File.contains(fragment: String): Boolean = exists() && isFile && readText().contains(fragment)

    companion object {
        const val LOCAL_CONFIG_FILE = "assets/js/firebase-config.local.js"
        const val CONFIG_MODULE = "assets/js/firebase-config.js"
        const val BOOTSTRAP_MODULE = "assets/js/firebase-app.js"
        const val LOCAL_CONFIG_MODULE = "assets/js/firebase-config.local.js"
        const val FOOTER_LOCAL_MODULE = "templates/footer.thyme → firebase-config.local.js"
        const val FOOTER_CONFIG_MODULE = "templates/footer.thyme → firebase-config.js"
        const val FOOTER_BOOTSTRAP_MODULE = "templates/footer.thyme → firebase-app.js"
        const val EXAMPLE_SURFACE = "site.yml.example → firebase:"
        const val MISSING_PROJECT_DIRECTORY = "<project-directory-missing>"

        private const val BUILD_DIRECTORY = "build"
    }
}
