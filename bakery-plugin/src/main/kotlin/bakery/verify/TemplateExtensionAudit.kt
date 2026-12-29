package bakery.verify

import java.io.File

/**
 * SS-8c / T-DATA-ONLY — the **template source extension** convention.
 *
 * Thymeleaf sources carry `.thyme` so they can be told apart from the `.html`
 * pages the bake produces. The expected extension and the audited directory are
 * site data; hidden dotfiles and non-template artifacts are ignored.
 */
public object TemplateExtensionAudit {
    public const val DEFAULT_EXTENSION: String = ".thyme"
    public const val MISSING_DIRECTORY: String = "<templates-directory-missing>"

    public data class WrongExtension(
        val file: String,
        val extension: String,
    )

    public fun audit(
        templatesDir: File,
        expected: String = DEFAULT_EXTENSION,
    ): List<WrongExtension> {
        if (!templatesDir.isDirectory) {
            return listOf(WrongExtension(MISSING_DIRECTORY, ""))
        }
        val wanted = expected.removePrefix(".").lowercase()
        return templatesDir
            .listFiles()
            .orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") }
            .map { it.name to it.extension.lowercase() }
            .filterNot { (_, extension) -> extension == wanted }
            .map { (name, extension) -> WrongExtension(name, ".$extension") }
            .sortedBy { it.file }
    }
}
