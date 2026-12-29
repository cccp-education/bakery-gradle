package bakery.image

import java.security.MessageDigest

public object ImageCacheKey {
    public fun sha256(vararg values: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        values.forEach {
            digest.update(it.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    public fun forRequest(
        prompt: String,
        model: String,
        width: Int,
        height: Int,
        seed: Long,
    ): String =
        sha256(
            ImagePromptBuilder.TEMPLATE_VERSION.toString(),
            prompt,
            model,
            width.toString(),
            height.toString(),
            seed.toString(),
        )
}
