package bakery.pos.forms

/**
 * In-memory order confirmation email mock: records every attempt,
 * never leaves the JVM. Mirrors the future SMTP order confirmation
 * (T-FIREBASE Cloud Function) without any network or secret.
 */
public class MockOrderEmailSender(
    shouldFail: Boolean = false,
) : FormChannel<OrderSubmission> {
    private var failing = shouldFail

    private val sentOrders = mutableListOf<OrderSubmission>()

    /** Orders the channel attempted to deliver, in insertion order. */
    public val sent: List<OrderSubmission> get() = sentOrders.toList()

    /** Forces the next deliveries to fail. */
    public fun failNext() {
        failing = true
    }

    override fun submit(submission: OrderSubmission): Boolean {
        sentOrders += submission
        return !failing
    }
}
