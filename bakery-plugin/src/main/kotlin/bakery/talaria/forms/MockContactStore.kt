package bakery.talaria.forms

/**
 * In-memory contact store mock mirroring the future Firestore collection
 * `contact_messages` (see EPIC T-FIREBASE). No SDK, no network, no secret.
 */
class MockContactStore(
    shouldFail: Boolean = false,
) : FormChannel<FormSubmission> {
    private var failing = shouldFail

    private val storedSubmissions = mutableListOf<FormSubmission>()

    /** Submissions persisted, in insertion order. */
    val stored: List<FormSubmission> get() = storedSubmissions.toList()

    /** Forces the next deliveries to fail. */
    fun failNext() {
        failing = true
    }

    override fun submit(submission: FormSubmission): Boolean {
        storedSubmissions += submission
        return !failing
    }
}
