package bakery.pos.orders

/**
 * The client checkout request (EPIC T-PAYMENT, US-3, decision D6).
 *
 * This is the *input* the browser is allowed to send to the Cloud Function
 * `checkout`: what is bought (`items`) and who buys it (`contact`). It never
 * carries a price nor a status — the server recomputes both from
 * [PriceCatalog].
 */
public data class CheckoutItem(
    val trainingId: String,
    val type: String,
    val moduleIds: List<String>,
    val quantity: Int = 1,
)

public data class CheckoutContact(
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
)

public data class CheckoutRequest(
    val items: List<CheckoutItem>,
    val contact: CheckoutContact,
)

/**
 * The item of the authoritative [CheckoutOrder]. Unlike [OrderItem] (the
 * persisted mock domain), it keeps the module selection even for a bloc: the
 * audit trail of what the learner actually bought.
 */
public data class CheckoutOrderItem(
    val trainingId: String,
    val trainingName: String,
    val type: String,
    val moduleIds: List<String>,
    val moduleLabel: String,
    val quantity: Int,
    val unitPrice: Int,
) {
    public fun totalPrice(): Int = unitPrice * quantity
}

/**
 * The authoritative order the server writes to `orders` and returns to the
 * client. Its `total` and `status` are decided by the server, never by the
 * browser (D6).
 */
public data class CheckoutOrder(
    val id: String,
    val createdAt: java.time.Instant,
    val items: List<CheckoutOrderItem>,
    val total: Int,
    val contact: CheckoutContact,
    val status: String,
)
