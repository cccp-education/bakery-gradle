package bakery.image

import java.io.File

public object ArticleScanner {
    private val EXCLUDED = setOf("index", "about", "contact", "archive", "tags", "404", "search")
    private val TITLE = Regex("(?m)^=\\s+(.+?)\\s*$")
    private val SUMMARY = Regex("(?m)^:(?:jbake-)?(?:summary|description):\\s*(.+?)\\s*$")
    private val TAGS = Regex("(?m)^:(?:jbake-)?tags:\\s*(.+?)\\s*$")

    public fun scan(
        contentDir: File,
        language: String,
    ): List<ArticleImage> {
        if (!contentDir.isDirectory) return emptyList()
        return contentDir
            .walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in setOf("adoc", "asciidoc") }
            .filter { !it.name.startsWith(".") }
            .filter { it.nameWithoutExtension.lowercase() !in EXCLUDED }
            .sortedBy { it.relativeTo(contentDir).invariantSeparatorsPath }
            .map { toArticle(contentDir, it, language) }
            .toList()
    }

    private fun toArticle(
        root: File,
        file: File,
        language: String,
    ): ArticleImage {
        val text = runCatching { file.readText() }.getOrDefault("")
        val relative = file.relativeTo(root).invariantSeparatorsPath.substringBeforeLast('.') + ".html"
        val title =
            TITLE
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.trim()
                .orEmpty()
                .ifBlank { file.nameWithoutExtension }
        val summary =
            SUMMARY
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.trim()
                .orEmpty()
        val tags =
            TAGS
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
        return ArticleImage(
            uri = "/$relative",
            title = title,
            summary = summary,
            tags = tags,
            language = language,
        )
    }
}
