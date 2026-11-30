package bakery.image.provider

import bakery.image.GeneratedImage
import bakery.image.ImageGenerationException
import bakery.image.ImageGenerationProvider
import bakery.image.ImageGenerationRequest
import java.net.URLEncoder

class PollinationsImageProvider(
    private val model: String = "flux",
    private val http: ImageHttp,
    private val baseUrl: String = "https://image.pollinations.ai",
) : ImageGenerationProvider {
    override val id: String = "pollinations"

    override fun generate(request: ImageGenerationRequest): GeneratedImage {
        val prompt = URLEncoder.encode(request.prompt, Charsets.UTF_8).replace("+", "%20")
        val seed = request.seed?.toString() ?: "0"
        val url =
            "$baseUrl/prompt/$prompt?width=${request.width}&height=${request.height}" +
                "&model=$model&nologo=true&seed=$seed"
        val response = http.get(url)
        if (response.status !in 200..299) {
            throw ImageGenerationException("pollinations HTTP ${response.status}")
        }
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("pollinations returned a non-image response")
        }
        return GeneratedImage(response.body, response.contentType, id, model)
    }
}
