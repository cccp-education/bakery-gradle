package bakery.image

class ImageGenerator(
    private val providers: List<ImageGenerationProvider>,
) {
    fun generate(request: ImageGenerationRequest): GeneratedImage {
        if (providers.isEmpty()) throw ImageGenerationException("no image provider configured")
        val failures = mutableListOf<String>()
        for (provider in providers) {
            try {
                return provider.generate(request)
            } catch (e: Exception) {
                failures += "${provider.id}: ${e.message ?: e::class.simpleName}"
            }
        }
        throw ImageGenerationException("all image providers failed: ${failures.joinToString("; ")}")
    }
}
