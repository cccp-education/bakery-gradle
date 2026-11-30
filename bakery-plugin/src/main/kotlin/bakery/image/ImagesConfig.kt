package bakery.image

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
data class ImagesConfig(
    val enabled: Boolean = false,
    val provider: String = "auto",
    val providerOrder: List<String> = listOf("cloudflare-flux", "huggingface", "gemini", "pollinations"),
    val cloudflareModel: String = "@cf/black-forest-labs/flux-1-schnell",
    val cloudflareSteps: Int = 4,
    val cloudflareAccountIdEnv: String = "CLOUDFLARE_ACCOUNT_ID",
    val cloudflareTokenEnv: String = "CLOUDFLARE_API_TOKEN",
    val huggingFaceModel: String = "black-forest-labs/FLUX.1-schnell",
    val huggingFaceTokenEnv: String = "HF_TOKEN",
    val geminiModel: String = "gemini-2.5-flash-image",
    val geminiApiKeyEnv: String = "GEMINI_API_KEY",
    val pollinationsModel: String = "flux",
    val pollinationsBaseUrl: String = "https://image.pollinations.ai",
    val width: Int = 1024,
    val height: Int = 1024,
    val style: String = "editorial illustration, flat, clean",
    val scope: String = "homepage",
    val maxPerRun: Int = 25,
    val force: Boolean = false,
    val dryRun: Boolean = false,
    val timeoutSeconds: Int = 60,
)
