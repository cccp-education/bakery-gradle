package bakery.pos.orders

/**
 * The tracking query (EPIC T-PAYMENT, US-4).
 *
 * The shop has no authenticated area: a learner finds their orders by the `TC-`
 * id from the confirmation e-mail, or by the e-mail/phone they typed at
 * checkout. All fields are optional; at least one must carry a real value.
 */
public data class TrackQuery(
    val orderId: String = "",
    val email: String = "",
    val phone: String = "",
)

/**
 * The tracking verdict — a sealed result, never an exception across the
 * function boundary (mirror of [CheckoutResult], US-4).
 *
 * An *unknown* order is not a rejection: it is a legitimate [Found] with an
 * empty list (the site renders "no result"). Only a query that carries no
 * identifier at all is [Rejected].
 */
public sealed interface TrackResult {
    public data class Found(
        val orders: List<CheckoutOrder>,
    ) : TrackResult

    public data class Rejected(
        val reason: String,
    ) : TrackResult
}

/**
 * The tracking domain (EPIC T-PAYMENT, US-4).
 *
 * The server is the only reader of `orders` (the Firestore rules deny client
 * writes and the callable is the sole listing path — decision D7). This object
 * is pure: it receives the already-fetched orders and resolves them against the
 * client query, so it stays deterministic in Cercle 1 (no Firestore, no SDK).
 */
public object OrderTracker {
    public const val MISSING_IDENTIFIER: String = "missing identifier (id, email or phone)"

    public fun find(
        orders: List<CheckoutOrder>,
        query: TrackQuery,
    ): TrackResult {
        val id = query.orderId.trim()
        val email = query.email.trim()
        val phone = query.phone.trim()

        if (id.isEmpty() && email.isEmpty() && phone.isEmpty()) {
            return TrackResult.Rejected(MISSING_IDENTIFIER)
        }

        if (id.isNotEmpty()) {
            return TrackResult.Found(orders.filter { it.id == id })
        }

        val groups = mutableListOf<List<CheckoutOrder>>()
        if (email.isNotEmpty()) {
            val wanted = email.lowercase()
            groups +=
                orders.filter {
                    it.contact.email
                        .trim()
                        .lowercase() == wanted
                }
        }
        if (phone.isNotEmpty()) {
            groups += orders.filter { it.contact.phone.trim() == phone }
        }

        return TrackResult.Found(mergeUnique(groups))
    }

    /**
     * Merges the e-mail and phone matches, de-duplicating by order id and
     * preserving the first-seen order (an order reachable by both keys appears
     * once).
     */
    public fun mergeUnique(groups: List<List<CheckoutOrder>>): List<CheckoutOrder> {
        val seen = mutableSetOf<String>()
        val merged = mutableListOf<CheckoutOrder>()
        for (group in groups) {
            for (order in group) {
                if (seen.add(order.id)) {
                    merged += order
                }
            }
        }
        return merged
    }
}
