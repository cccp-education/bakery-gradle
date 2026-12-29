package bakery.image

public object ImagePromptBuilder {
    public const val TEMPLATE_VERSION: Int = 1
    private const val MAX_PROMPT = 1800

    public fun build(
        article: ArticleImage,
        style: String,
    ): String {
        val topics =
            article.tags
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(", ")
        val summary = article.summary.replace(Regex("\\s+"), " ").trim()
        val title = article.title.replace(Regex("\\s+"), " ").trim()
        val parts =
            buildList {
                add("Editorial illustration for a blog article titled \"$title\".")
                if (topics.isNotBlank()) add("Topics: $topics.")
                if (summary.isNotBlank()) add("Context: $summary.")
                if (style.isNotBlank()) add("Style: ${style.trim()}.")
                add("No text, no letters, no watermark. Clean composition, 16:9.")
            }
        return parts.joinToString(" ").take(MAX_PROMPT)
    }
}
