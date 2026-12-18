package bakery.talaria.forms

/** Outcome of a form submission through [FormSubmissionService]. */
sealed interface SubmissionResult {
    /** Message delivered; at least one channel succeeded (resilient). */
    data class Delivered(
        val emailSent: Boolean,
        val stored: Boolean,
    ) : SubmissionResult {
        val isSuccess: Boolean get() = emailSent || stored
    }

    /** Honey-pot filled — fake success to fool bots, nothing recorded. */
    data object HoneypotFake : SubmissionResult

    /** Invalid payload rejected before any channel was touched. */
    data class Rejected(
        val errors: List<FormError>,
    ) : SubmissionResult
}
