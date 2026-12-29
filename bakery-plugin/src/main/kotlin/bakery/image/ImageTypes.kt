package bakery.image

data class ArticleImage(
    val uri: String,
    val title: String,
    val summary: String = "",
    val tags: List<String> = emptyList(),
    val language: String = "fr",
)

data class GeneratedImageAsset(
    val uri: String,
    val relativePath: String,
    val promptHash: String,
    val seed: Long,
    val provider: String,
    val model: String,
    val bytes: Long,
    val fallback: Boolean = false,
)
