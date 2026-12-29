package bakery.site.deploy

import bakery.i18n.audit.DiagramIntegrity
import bakery.i18n.variant.VariantLayout
import java.io.File

/**
 * SS-7-6 — the read-only diagram-integrity audit over the **source** corpus:
 * a produced `images/` SVG that cannot paint is a blank diagram the reader would
 * receive (CHE-DIAGRAM). The site-owned baseline names the known debt; a new
 * blank fails.
 */
public object DiagramIntegrityAudit {
    public data class Violation(
        val path: String,
    )

    public fun audit(
        layout: VariantLayout,
        languages: List<String>,
        referenceLanguage: String,
        baseline: Set<String> = emptySet(),
    ): List<Violation> {
        val roots =
            buildList {
                add(layout.referenceContent.resolve("blog"))
                languages
                    .filter { it != referenceLanguage }
                    .forEach { add(layout.content(it).resolve("blog")) }
            }
        return roots
            .filter { it.isDirectory }
            .flatMap { root ->
                root
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "svg" && it.parentFile?.name == "images" }
                    .mapNotNull { image ->
                        val relative = image.relativeTo(layout.bakeRoot).path
                        if (relative in baseline || !DiagramIntegrity.isBlankSvg(image.readText(Charsets.UTF_8))) {
                            null
                        } else {
                            Violation(relative)
                        }
                    }
            }
    }

    public fun baselineEntries(text: String): Set<String> =
        text
            .lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    public fun baselineFile(
        site: File,
        path: String,
    ): Set<String> =
        if (path.isBlank()) {
            emptySet()
        } else {
            site
                .resolve(path)
                .takeIf { it.isFile }
                ?.readText(Charsets.UTF_8)
                ?.let(::baselineEntries)
                .orEmpty()
        }
}
