package bakery.pos.forms

/**
 * In-memory order store mock mirroring the future Firestore collection
 * `orders` (see EPIC T-FIREBASE). No SDK, no network, no secret.
 */
public class MockOrderStore(
    shouldFail: Boolean = false,
) : FormChannel<OrderSubmission> {
    private var failing = shouldFail

    private val storedOrders = mutableListOf<OrderSubmission>()

    /** Orders persisted, in insertion order. */
    public val stored: List<OrderSubmission> get() = storedOrders.toList()

    /** Forces the next deliveries to fail. */
    public fun failNext() {
        failing = true
    }

    override fun submit(submission: OrderSubmission): Boolean {
        storedOrders += submission
        return !failing
    }
}
