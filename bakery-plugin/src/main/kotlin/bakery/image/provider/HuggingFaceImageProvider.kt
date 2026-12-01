package bakery.image.provider

import bakery.image.GeneratedImage
import bakery.image.ImageGenerationException
import bakery.image.ImageGenerationProvider
import bakery.image.ImageGenerationRequest
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/**
 * BKY-ARTICLE-IMAGES — shared binary text-to-image adapter for Hugging Face
 * Inference (`api-inference.huggingface.co/models/<model>`): the provider
 * answers with the image bytes directly (a binary image content type).
 *
 * Two consumers share this contract (factorisation "seuil à 2"):
 * [HuggingFaceImageProvider] (`black-forest-labs/FLUX.1-schnell`) and
 * [QwenImageProvider] (`Qwen/Qwen-Image`). Only the `id` and the model differ.
 */
open class HfInferenceImageProvider(
    private val providerId: String,
    private val token: String,
    private val model: String,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api-inference.huggingface.co/models",
) : ImageGenerationProvider {
    final override val id: String get() = providerId
    private val mapper = jacksonObjectMapper()

    final override fun generate(request: ImageGenerationRequest): GeneratedImage {
        val response =
            http.postJson(
                "$baseUrl/$model",
                mapOf("Authorization" to "Bearer $token", "Accept" to "image/png"),
                mapper.writeValueAsString(mapOf("inputs" to request.prompt)),
            )
        if (response.status !in 200..299) {
            throw ImageGenerationException("$providerId HTTP ${response.status}")
        }
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("$providerId returned a non-image response")
        }
        return GeneratedImage(response.body, response.contentType, providerId, model)
    }
}

class HuggingFaceImageProvider(
    token: String,
    model: String = "black-forest-labs/FLUX.1-schnell",
    http: ImageHttp,
    baseUrl: String = "https://api-inference.huggingface.co/models",
) : HfInferenceImageProvider("huggingface", token, model, http, baseUrl)
