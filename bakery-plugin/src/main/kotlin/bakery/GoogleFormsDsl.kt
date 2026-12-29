package bakery

/**
 * DSL configuration for Google Forms embed — BKY-JB-3.
 *
 * Usage:
 * ```
 * bakery { googleForms { formId = "1ABCDEF-x1234567890" } }
 * ```
 */
public open class GoogleFormsDsl(
    public var formId: String = "",
    public var width: String = "640",
    public var height: String = "800",
    public var allowMultiple: Boolean = false,
)
