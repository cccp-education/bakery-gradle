package bakery.site.structure

/**
 * BKY-SITE-STRUCTURES SS-1 — the verdict of [SiteStructureValidator].
 *
 * A single `Valid` object on success, and an exhaustive list of actionable
 * findings on failure (never a silent partial acceptance).
 */
public sealed interface SiteStructureValidation {
    public val isValid: Boolean

    public object Valid : SiteStructureValidation {
        override val isValid: Boolean = true
    }

    public data class Invalid(
        val findings: List<String>,
    ) : SiteStructureValidation {
        init {
            require(findings.isNotEmpty()) { "Invalid must carry at least one finding" }
        }

        override val isValid: Boolean = false
    }
}
