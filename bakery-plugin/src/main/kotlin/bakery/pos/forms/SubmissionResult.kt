package bakery.pos.forms

/** Outcome of a form submission through [FormSubmissionService]. */
public sealed interface SubmissionResult {
    /** Message delivered; at least one channel succeeded (resilient). */
    public data class Delivered(
        val emailSent: Boolean,
        val stored: Boolean,
    ) : SubmissionResult {
        val isSuccess: Boolean get() = emailSent || stored
    }

    /** Honey-pot filled — fake success to fool bots, nothing recorded. */
    public data object HoneypotFake : SubmissionResult

    /** Invalid payload rejected before any channel was touched. */
    public data class Rejected(
        val errors: List<FormError>,
    ) : SubmissionResult
}
