package bakery.image.provider

import bakery.image.GeneratedImage
import bakery.image.ImageGenerationException
import bakery.image.ImageGenerationProvider
import bakery.image.ImageGenerationRequest
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.util.Base64

class CloudflareFluxProvider(
    private val accountId: String,
    private val token: String,
    private val model: String = "@cf/black-forest-labs/flux-1-schnell",
    private val steps: Int = 4,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api.cloudflare.com/client/v4",
) : ImageGenerationProvider {
    override val id: String = "cloudflare-flux"
    private val mapper = jacksonObjectMapper()

    override fun generate(request: ImageGenerationRequest): GeneratedImage {
        val payload =
            mutableMapOf<String, Any>(
                "prompt" to request.prompt,
                "steps" to steps.coerceIn(1, 8),
            )
        request.seed?.let { payload["seed"] = it }
        val response =
            http.postJson(
                "$baseUrl/accounts/$accountId/ai/run/$model",
                mapOf("Authorization" to "Bearer $token"),
                mapper.writeValueAsString(payload),
            )
        if (response.status !in 200..299) {
            throw ImageGenerationException("cloudflare-flux HTTP ${response.status}")
        }
        val node =
            runCatching { mapper.readTree(response.body.toString(Charsets.UTF_8)) }.getOrNull()
                ?: throw ImageGenerationException("cloudflare-flux returned invalid JSON")
        val encoded = node.path("result").path("image").asText("")
        if (encoded.isBlank()) throw ImageGenerationException("cloudflare-flux returned no image")
        return GeneratedImage(Base64.getDecoder().decode(encoded), "image/jpeg", id, model)
    }
}
