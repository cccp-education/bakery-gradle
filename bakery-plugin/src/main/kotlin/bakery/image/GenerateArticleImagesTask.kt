package bakery.image

import image.ImageGenerator
import image.ImageNormalizer
import image.ImagePurpose
import image.ImageRequest
import image.provider.ImageProviderResolver
import image.provider.ImageProvidersConfig
import image.provider.JavaImageHttp
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "External AI image generation; delta handled by the manifest")
public abstract class GenerateArticleImagesTask : DefaultTask() {
    @get:Internal
    public var contentDir: File? = null

    @get:Internal
    public var assetsDir: File? = null

    @get:Internal
    public var manifestFile: File? = null

    @get:Internal
    public var language: String = "fr"

    @get:Internal
    public var config: ImagesConfig = ImagesConfig()

    @get:Internal
    public var envReader: (String) -> String? = { System.getenv(it) }

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    public fun generateImages() {
        val content = contentDir
        val assets = assetsDir
        val manifest = manifestFile
        if (content == null || assets == null || manifest == null) {
            logger.warn("[images] contentDir/assetsDir/manifestFile not configured — skipping")
            return
        }
        if (!config.enabled) {
            logger.lifecycle("[images] disabled (bakery.images.enabled=false)")
            return
        }
        val articles = ArticleScanner.scan(content, language)
        val selected = ArticleImagePlanner.select(articles, config.scope, config.maxPerRun)
        val current = ImageManifestStore.read(manifest)
        val entries = current.entries.toMutableMap()
        val providers =
            ImageProviderResolver.resolve(
                imageProvidersConfig(config),
                envReader,
                JavaImageHttp(config.timeoutSeconds.toLong()),
            )
        val imageGenerator = ImageGenerator(providers)
        var generated = 0
        var skipped = 0
        var fallback = 0
        for (article in selected) {
            val prompt = ImagePromptBuilder.build(article, config.style)
            val seed = seedFor(article.uri, prompt)
            val cacheKey = ImageCacheKey.forRequest(prompt, config.provider, config.width, config.height, seed)
            val relative = relativePath(article.uri, language)
            val output = File(assets, relative)
            val existing = entries[article.uri]
            if (!config.force && existing?.promptHash == cacheKey && output.isFile) {
                entries[article.uri] = existing.copy(attribution = ArticleImageAttributionReader.read(output))
                skipped++
                continue
            }
            if (config.dryRun) {
                logger.lifecycle("[images] would generate ${article.uri}")
                continue
            }
            try {
                val request = ImageRequest.forPurpose(prompt, ImagePurpose.OG_CARD, seed)
                val asset = imageGenerator.generate(request)
                val normalized = ImageNormalizer.normalize(asset.bytes, request.dimensions, request.format)
                output.parentFile?.mkdirs()
                output.writeBytes(normalized)
                entries[article.uri] =
                    GeneratedImageAsset(
                        uri = article.uri,
                        relativePath = relative,
                        promptHash = cacheKey,
                        seed = seed,
                        provider = asset.provider,
                        model = modelFor(asset.provider, config),
                        bytes = output.length(),
                        attribution = ArticleImageAttributionReader.read(output),
                    )
                generated++
            } catch (e: Exception) {
                logger.warn("[images] ${article.uri} failed: ${e.message}")
                fallback++
            }
        }
        ImageManifestStore.write(manifest, current.copy(entries = entries))
        logger.lifecycle(
            "[images] generated=$generated skipped=$skipped fallback=$fallback total=${selected.size} provider=${config.provider}",
        )
    }

    private fun imageProvidersConfig(config: ImagesConfig): ImageProvidersConfig =
        ImageProvidersConfig(
            provider = config.provider,
            providerOrder = config.providerOrder,
            cloudflareAccountIdEnv = config.cloudflareAccountIdEnv,
            cloudflareTokenEnv = config.cloudflareTokenEnv,
            cloudflareModel = config.cloudflareModel,
            cloudflareSteps = config.cloudflareSteps,
            cloudflareBaseUrl = config.cloudflareBaseUrl,
            huggingFaceTokenEnv = config.huggingFaceTokenEnv,
            huggingFaceModel = config.huggingFaceModel,
            huggingFaceBaseUrl = config.huggingFaceBaseUrl,
            qwenApiKeyEnv = config.qwenApiKeyEnv,
            qwenModel = config.qwenModel,
            qwenBaseUrl = config.qwenBaseUrl,
            geminiApiKeyEnv = config.geminiApiKeyEnv,
            geminiModel = config.geminiModel,
            geminiBaseUrl = config.geminiBaseUrl,
            pollinationsModel = config.pollinationsModel,
            pollinationsBaseUrl = config.pollinationsBaseUrl,
        )

    private fun modelFor(
        provider: String,
        config: ImagesConfig,
    ): String =
        when (provider) {
            "cloudflare-flux" -> config.cloudflareModel
            "huggingface" -> config.huggingFaceModel
            "qwen-image" -> config.qwenModel
            "gemini" -> config.geminiModel
            "pollinations" -> config.pollinationsModel
            else -> provider
        }

    private fun seedFor(
        uri: String,
        prompt: String,
    ): Long = ImageCacheKey.sha256(uri, prompt).take(15).toLong(16)

    private fun relativePath(
        uri: String,
        lang: String,
    ): String {
        val clean = uri.removePrefix("/").removeSuffix(".html")
        return "og-images/$lang/$clean.png"
    }
}
