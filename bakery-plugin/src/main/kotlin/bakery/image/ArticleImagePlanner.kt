package bakery.image

public object ArticleImagePlanner {
    private const val HOMEPAGE_COUNT = 3

    public fun select(
        articles: List<ArticleImage>,
        scope: String,
        maxPerRun: Int,
    ): List<ArticleImage> {
        if (maxPerRun <= 0) return emptyList()
        val scoped =
            when (scope.trim().lowercase()) {
                "all" -> articles
                else -> articles.take(HOMEPAGE_COUNT)
            }
        return scoped.take(maxPerRun)
    }
}
