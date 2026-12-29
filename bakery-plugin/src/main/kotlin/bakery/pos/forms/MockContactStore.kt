package bakery.pos.forms

/**
 * In-memory contact store mock mirroring the future Firestore collection
 * `contact_messages` (see EPIC T-FIREBASE). No SDK, no network, no secret.
 */
public class MockContactStore(
    shouldFail: Boolean = false,
) : FormChannel<FormSubmission> {
    private var failing = shouldFail

    private val storedSubmissions = mutableListOf<FormSubmission>()

    /** Submissions persisted, in insertion order. */
    public val stored: List<FormSubmission> get() = storedSubmissions.toList()

    /** Forces the next deliveries to fail. */
    public fun failNext() {
        failing = true
    }

    override fun submit(submission: FormSubmission): Boolean {
        storedSubmissions += submission
        return !failing
    }
}
