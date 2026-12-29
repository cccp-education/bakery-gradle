package bakery

/**
 * DSL configuration for Analytics + Newsletter — BKY-JB-5.
 *
 * Usage:
 * ```
 * bakery {
 *     analytics {
 *         provider = "plausible"
 *         domain = "my-site.com"
 *         scriptSrc = "https://plausible.io/js/script.js"
 *     }
 *     newsletter {
 *         enabled = true
 *         provider = "mailchimp"
 *         endpoint = "https://mailchimp.us1.list-manage.com/subscribe/post?u=xxx&id=yyy"
 *     }
 * }
 * ```
 */
public open class AnalyticsDsl(
    public var provider: String = "",
    public var domain: String = "",
    public var scriptSrc: String = "",
)

public open class NewsletterDsl(
    public var enabled: Boolean = false,
    public var provider: String = "",
    public var endpoint: String = "",
)
