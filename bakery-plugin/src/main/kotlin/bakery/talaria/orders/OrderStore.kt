package bakery.talaria.orders

/**
 * Store for persisting orders.
 */
interface OrderStore {
    /**
     * Saves the given order.
     */
    fun save(order: Order)

    /**
     * Finds an order by its id.
     * @return the order if found, null otherwise
     */
    fun findById(id: String): Order?

    /**
     * Returns all orders.
     */
    fun findAll(): List<Order>
}
