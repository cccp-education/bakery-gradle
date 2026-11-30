package bakery.image.provider

import bakery.image.GeneratedImage
import bakery.image.ImageGenerationException
import bakery.image.ImageGenerationProvider
import bakery.image.ImageGenerationRequest
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

class HuggingFaceImageProvider(
    private val token: String,
    private val model: String = "black-forest-labs/FLUX.1-schnell",
    private val http: ImageHttp,
    private val baseUrl: String = "https://api-inference.huggingface.co/models",
) : ImageGenerationProvider {
    override val id: String = "huggingface"
    private val mapper = jacksonObjectMapper()

    override fun generate(request: ImageGenerationRequest): GeneratedImage {
        val response =
            http.postJson(
                "$baseUrl/$model",
                mapOf("Authorization" to "Bearer $token", "Accept" to "image/png"),
                mapper.writeValueAsString(mapOf("inputs" to request.prompt)),
            )
        if (response.status !in 200..299) {
            throw ImageGenerationException("huggingface HTTP ${response.status}")
        }
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("huggingface returned a non-image response")
        }
        return GeneratedImage(response.body, response.contentType, id, model)
    }
}
