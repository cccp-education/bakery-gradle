package bakery.pos.orders

/**
 * Mock implementation of OrderStore that keeps orders in memory.
 */
public class MockOrderStore : OrderStore {
    private val orders = mutableListOf<Order>()

    override fun save(order: Order) {
        orders.add(order)
    }

    override fun findById(id: String): Order? = orders.firstOrNull { it.id == id }

    override fun findAll(): List<Order> = orders.toList()
}
