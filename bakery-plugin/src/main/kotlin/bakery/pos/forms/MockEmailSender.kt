package bakery.pos.forms

/** In-memory email channel mock: records every attempt, never leaves the JVM. */
public class MockEmailSender(
    shouldFail: Boolean = false,
) : FormChannel<FormSubmission> {
    private var failing = shouldFail

    private val sentSubmissions = mutableListOf<FormSubmission>()

    /** Submissions the mock attempted to deliver, in insertion order. */
    public val sent: List<FormSubmission> get() = sentSubmissions.toList()

    /** Forces the next deliveries to fail. */
    public fun failNext() {
        failing = true
    }

    override fun submit(submission: FormSubmission): Boolean {
        sentSubmissions += submission
        return !failing
    }
}
