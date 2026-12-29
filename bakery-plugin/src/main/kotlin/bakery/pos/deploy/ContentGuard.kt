package bakery.pos.deploy

import bakery.pos.loadPosSpec
import java.io.File

public data class ForbiddenWording(
    val file: String,
    val phrase: String,
)

public data class ContentReport(
    val violations: List<ForbiddenWording>,
) {
    val isSuccess: Boolean get() = violations.isEmpty()
}

/**
 * Guards the editorial positioning of the site source.
 *
 * The storefront sells ready-made training modules — it is a *training seller*,
 * not a `Qualiopi` certified training organism (OF). Any leftover claim
 * pretending otherwise (regulatory wording copied from the sibling institutional
 * sites) is misleading and must fail the build.
 *
 * The guard recursively audits the JBake source directory and reports every source
 * file quoting a forbidden phrase (case-insensitive). Hidden entries and build
 * output are ignored; unreadable binary artefacts are skipped.
 */
public class ContentGuard(
    private val phrases: List<String> = loadPosSpec(File(System.getProperty("site.projectDir", "."))).content.forbiddenPhrases,
) {
    public fun forbiddenPhrases(): List<String> = phrases

    public fun verify(sourceDir: File): ContentReport {
        if (!sourceDir.exists() || !sourceDir.isDirectory) {
            return ContentReport(listOf(ForbiddenWording(MISSING_DIRECTORY, MISSING_DIRECTORY)))
        }
        val violations =
            sourceDir
                .walkTopDown()
                .filter { it.isFile }
                .filterNot { isIgnored(it, sourceDir) }
                .flatMap { file -> violationsOf(file, sourceDir) }
                .sortedWith(compareBy({ it.file }, { it.phrase }))
                .toList()
        return ContentReport(violations)
    }

    private fun violationsOf(
        file: File,
        sourceDir: File,
    ): List<ForbiddenWording> {
        val text =
            try {
                file.readText()
            } catch (_: Exception) {
                return emptyList()
            }
        val relativePath =
            sourceDir
                .toPath()
                .relativize(file.toPath())
                .toString()
                .replace('\\', '/')
        return phrases
            .filter { text.contains(it, ignoreCase = true) }
            .map { ForbiddenWording(relativePath, it) }
    }

    private fun isIgnored(
        file: File,
        sourceDir: File,
    ): Boolean =
        sourceDir
            .toPath()
            .relativize(file.toPath())
            .map { it.toString() }
            .any { it.startsWith(".") || it == BUILD_DIRECTORY }

    public companion object {
        public const val MISSING_DIRECTORY: String = "<source-directory-missing>"

        private const val BUILD_DIRECTORY = "build"
    }
}
