package bakery.image.provider

import bakery.image.ImageGenerationProvider
import bakery.image.ImagesConfig

object ImageProviderResolver {
    fun resolve(
        config: ImagesConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): List<ImageGenerationProvider> {
        val ids =
            if (config.provider.trim().equals("auto", ignoreCase = true)) {
                config.providerOrder
            } else {
                listOf(config.provider)
            }
        return ids.mapNotNull { id -> build(id.trim(), config, env, http) }
    }

    private fun build(
        id: String,
        config: ImagesConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): ImageGenerationProvider? =
        when (id) {
            "cloudflare-flux" -> {
                val account = env(config.cloudflareAccountIdEnv).orEmpty()
                val token = env(config.cloudflareTokenEnv).orEmpty()
                if (account.isBlank() || token.isBlank()) {
                    null
                } else {
                    CloudflareFluxProvider(
                        account,
                        token,
                        config.cloudflareModel,
                        config.cloudflareSteps,
                        http,
                        config.cloudflareBaseUrl,
                    )
                }
            }
            "huggingface" -> {
                val token = env(config.huggingFaceTokenEnv).orEmpty()
                if (token.isBlank()) {
                    null
                } else {
                    HuggingFaceImageProvider(token, config.huggingFaceModel, http, config.huggingFaceBaseUrl)
                }
            }
            "gemini" -> {
                val key = firstKey(config.geminiApiKeyEnv, env)
                if (key.isBlank()) {
                    null
                } else {
                    GeminiImageProvider(key, config.geminiModel, http, config.geminiBaseUrl)
                }
            }
            "pollinations" -> PollinationsImageProvider(config.pollinationsModel, http, config.pollinationsBaseUrl)
            "qwen-image" -> {
                val key = firstKey(config.qwenApiKeyEnv, env)
                if (key.isBlank()) {
                    null
                } else {
                    QwenImageProvider(key, config.qwenModel, http, config.qwenBaseUrl)
                }
            }
            else -> null
        }

    private fun firstKey(
        envName: String,
        env: (String) -> String?,
    ): String {
        env(envName)?.takeIf { it.isNotBlank() }?.let { return it }
        for (index in 1..9) {
            env("${envName}_$index")?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return ""
    }
}
