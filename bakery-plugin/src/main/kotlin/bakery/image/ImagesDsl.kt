package bakery.image

class ImagesDsl {
    var enabled: Boolean = false
    var provider: String = "auto"
    var providerOrder: String = "cloudflare-flux,huggingface,gemini,pollinations"
    var style: String = "editorial illustration, flat, clean"
    var scope: String = "homepage"
    var maxPerRun: Int = 25
    var width: Int = 1024
    var height: Int = 1024
    var force: Boolean = false
    var dryRun: Boolean = false
}
