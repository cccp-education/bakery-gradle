package bakery.site.structure

/**
 * BKY-SITE-STRUCTURES SS-5 — the verdict of [SiteStructureVerifier].
 */
sealed interface SiteStructureVerification {
    val isValid: Boolean

    object Valid : SiteStructureVerification {
        override val isValid: Boolean = true
    }

    data class Invalid(
        val findings: List<String>,
    ) : SiteStructureVerification {
        init {
            require(findings.isNotEmpty()) { "Invalid must carry at least one finding" }
        }

        override val isValid: Boolean = false
    }
}
