package bakery.pos.orders

/**
 * Store for persisting orders.
 */
public interface OrderStore {
    /**
     * Saves the given order.
     */
    public fun save(order: Order)

    /**
     * Finds an order by its id.
     * @return the order if found, null otherwise
     */
    public fun findById(id: String): Order?

    /**
     * Returns all orders.
     */
    public fun findAll(): List<Order>
}
