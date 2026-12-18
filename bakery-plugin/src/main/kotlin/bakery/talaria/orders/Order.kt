package bakery.talaria.orders

import java.time.Instant

/**
 * Represents a customer order.
 */
data class Order(
    val id: String, // TC-YYYYMMDD-NNNN
    val createdAt: Instant,
    val items: List<OrderItem>,
    val contact: ContactId, // email or phone
    val total: Int, // total amount in euros
    val status: String, // e.g., "PAYE"
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(items.isNotEmpty()) { "items must not be empty" }
        require(contact != null) { "contact must not be null" }
        require(total >= 0) { "total must be >= 0" }
        require(status.isNotBlank()) { "status must not be blank" }
    }

    /**
     * Returns the total price calculated from items.
     * This should match the `total` field.
     */
    fun calculatedTotal(): Int = items.sumOf { it.totalPrice() }
}
