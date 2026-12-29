package bakery.verify

import java.io.File

/**
 * SS-8c / T-DATA-ONLY — the **dead internal link** audit of a baked site.
 *
 * Every local `href` ending in `.html` must resolve to a file the bake produced.
 * External URLs, anchors, `mailto:`/`tel:` and static assets are ignored. The
 * audited pages are site data: bakery never assumes a navigation.
 */
public object LinkIntegrityAudit {
    public data class DeadLink(
        val sourcePage: String,
        val target: String,
    )

    private val HREF = Regex("""href="([^"]*)"""")

    public fun internalLinks(html: String): List<String> =
        HREF
            .findAll(html)
            .map { it.groupValues[1] }
            .filterNot { it.startsWith("http://") || it.startsWith("https://") }
            .map { it.substringBefore("?").substringBefore("#") }
            .filter { it.endsWith(".html") && it.isNotBlank() }
            .distinct()
            .toList()

    public fun audit(
        outputDir: File,
        pages: List<String>,
    ): List<DeadLink> {
        if (!outputDir.isDirectory) {
            return pages.map { DeadLink(it, it) }
        }
        return pages
            .filter { File(outputDir, it).isFile }
            .flatMap { page ->
                internalLinks(File(outputDir, page).readText(Charsets.UTF_8))
                    .filterNot { File(outputDir, it).isFile }
                    .map { DeadLink(page, it) }
            }
    }
}
