package bakery.image

data class ArticleImage(
    val uri: String,
    val title: String,
    val summary: String = "",
    val tags: List<String> = emptyList(),
    val language: String = "fr",
)

data class ImageGenerationRequest(
    val prompt: String,
    val width: Int = 1024,
    val height: Int = 1024,
    val seed: Long? = null,
)

class GeneratedImage(
    val bytes: ByteArray,
    val mimeType: String,
    val provider: String,
    val model: String,
)

interface ImageGenerationProvider {
    val id: String

    fun generate(request: ImageGenerationRequest): GeneratedImage
}

class ImageGenerationException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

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
