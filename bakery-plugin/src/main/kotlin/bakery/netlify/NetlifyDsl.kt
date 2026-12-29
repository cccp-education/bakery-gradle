package bakery.netlify

/**
 * DSL surface for the Netlify target:
 *
 * ```
 * bakery {
 *   netlify {
 *     siteId = "…"
 *     tokenEnv = "NETLIFY_AUTH_TOKEN"
 *   }
 * }
 * ```
 *
 * Every field mirrors [NetlifyConfig]; the cascade is applied by
 * [NetlifyConfigResolver] (CLI > gradle.properties > DSL > site.yml > default).
 */
public open class NetlifyDsl {
    public var siteId: String = ""
    public var tokenEnv: String = "NETLIFY_AUTH_TOKEN"
    public var verifyUrl: String = ""

    /** Comma-separated extra exclusions. */
    public var exclude: String = ""
    public var message: String = "bakery deploy"
    public var force: Boolean = false
    public var dryRun: Boolean = false

    public var tomlEnabled: Boolean = false
    public var tomlPublishDir: String = ""
    public var tomlNotFound: String = "/404.html"
    public var tomlSecurityHeaders: Boolean = true
    public var tomlRedirects: Boolean = false
}
