package bakery.site.structure

/**
 * BKY-SITE-STRUCTURES SS-5 — the verdict of [SiteStructureVerifier].
 */
public sealed interface SiteStructureVerification {
    public val isValid: Boolean

    public object Valid : SiteStructureVerification {
        override val isValid: Boolean = true
    }

    public data class Invalid(
        val findings: List<String>,
    ) : SiteStructureVerification {
        init {
            require(findings.isNotEmpty()) { "Invalid must carry at least one finding" }
        }

        override val isValid: Boolean = false
    }
}
