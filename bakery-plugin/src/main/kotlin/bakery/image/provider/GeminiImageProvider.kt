package bakery.image.provider

import bakery.image.GeneratedImage
import bakery.image.ImageGenerationException
import bakery.image.ImageGenerationProvider
import bakery.image.ImageGenerationRequest
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.util.Base64

class GeminiImageProvider(
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash-image",
    private val http: ImageHttp,
    private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
) : ImageGenerationProvider {
    override val id: String = "gemini"
    private val mapper = jacksonObjectMapper()

    override fun generate(request: ImageGenerationRequest): GeneratedImage {
        val payload =
            mapOf(
                "contents" to listOf(mapOf("parts" to listOf(mapOf("text" to request.prompt)))),
                "generationConfig" to mapOf("responseModalities" to listOf("IMAGE")),
            )
        val response =
            http.postJson(
                "$baseUrl/models/$model:generateContent",
                mapOf("x-goog-api-key" to apiKey),
                mapper.writeValueAsString(payload),
            )
        if (response.status !in 200..299) {
            throw ImageGenerationException("gemini HTTP ${response.status}")
        }
        val node =
            runCatching { mapper.readTree(response.body.toString(Charsets.UTF_8)) }.getOrNull()
                ?: throw ImageGenerationException("gemini returned invalid JSON")
        val parts =
            node
                .path("candidates")
                .firstOrNull()
                ?.path("content")
                ?.path("parts")
        val inline =
            parts?.firstOrNull { it.has("inlineData") }?.path("inlineData")
                ?: parts?.firstOrNull { it.has("inline_data") }?.path("inline_data")
                ?: throw ImageGenerationException("gemini returned no image")
        val encoded = inline.path("data").asText("")
        if (encoded.isBlank()) throw ImageGenerationException("gemini returned no image")
        val mime = inline.path("mimeType").asText(inline.path("mime_type").asText("image/png"))
        return GeneratedImage(Base64.getDecoder().decode(encoded), mime, id, model)
    }
}
