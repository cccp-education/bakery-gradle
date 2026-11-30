package bakery.image

import bakery.image.provider.ImageHttp
import bakery.image.provider.ImageProviderResolver
import bakery.image.provider.JavaImageHttp
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO

@DisableCachingByDefault(because = "External AI image generation; delta handled by the manifest")
abstract class GenerateArticleImagesTask : DefaultTask() {
    @get:Internal
    var contentDir: File? = null

    @get:Internal
    var assetsDir: File? = null

    @get:Internal
    var manifestFile: File? = null

    @get:Internal
    var language: String = "fr"

    @get:Internal
    var config: ImagesConfig = ImagesConfig()

    @get:Internal
    var envReader: (String) -> String? = { System.getenv(it) }

    @get:Internal
    var http: ImageHttp? = null

    @get:Internal
    var generator: ImageGenerator? = null

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun generateImages() {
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
        val imageGenerator =
            generator ?: ImageGenerator(
                ImageProviderResolver.resolve(
                    config,
                    envReader,
                    http ?: JavaImageHttp(config.timeoutSeconds.toLong()),
                ),
            )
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
                skipped++
                continue
            }
            if (config.dryRun) {
                logger.lifecycle("[images] would generate ${article.uri}")
                continue
            }
            try {
                val image = imageGenerator.generate(ImageGenerationRequest(prompt, config.width, config.height, seed))
                writePng(image.bytes, output, config.width, config.width * 9 / 16)
                entries[article.uri] =
                    GeneratedImageAsset(
                        uri = article.uri,
                        relativePath = relative,
                        promptHash = cacheKey,
                        seed = seed,
                        provider = image.provider,
                        model = image.model,
                        bytes = output.length(),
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

    private fun writePng(
        bytes: ByteArray,
        output: File,
        targetWidth: Int,
        targetHeight: Int,
    ) {
        val source =
            ImageIO.read(ByteArrayInputStream(bytes))
                ?: throw ImageGenerationException("provider returned an undecodable image")
        val targetRatio = targetWidth.toDouble() / targetHeight
        val sourceRatio = source.width.toDouble() / source.height
        val cropWidth = if (sourceRatio > targetRatio) (source.height * targetRatio).toInt() else source.width
        val cropHeight = if (sourceRatio > targetRatio) source.height else (source.width / targetRatio).toInt()
        val cropped =
            source.getSubimage(
                (source.width - cropWidth) / 2,
                (source.height - cropHeight) / 2,
                cropWidth,
                cropHeight,
            )
        val scaled = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB)
        val graphics = scaled.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.drawImage(cropped, 0, 0, targetWidth, targetHeight, null)
        } finally {
            graphics.dispose()
        }
        output.parentFile?.mkdirs()
        if (!ImageIO.write(scaled, "png", output)) {
            throw ImageGenerationException("PNG writer unavailable")
        }
    }
}
