package bakery.image

public class ImagesDsl {
    public var enabled: Boolean = false
    public var provider: String = "auto"
    public var providerOrder: String = "cloudflare-flux,huggingface,gemini,pollinations"
    public var style: String = "editorial illustration, flat, clean"
    public var scope: String = "homepage"
    public var maxPerRun: Int = 25
    public var width: Int = 1024
    public var height: Int = 1024
    public var force: Boolean = false
    public var dryRun: Boolean = false
}
