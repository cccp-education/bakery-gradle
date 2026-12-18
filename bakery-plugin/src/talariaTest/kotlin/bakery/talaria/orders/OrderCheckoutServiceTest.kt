package bakery.talaria.orders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.time.Instant

class OrderCheckoutServiceTest {
    private fun createTestOrder(total: Int = 60): Order {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 1,
                unitPrice = total,
            )
        return Order(
            id = "TC-20260913-0001",
            createdAt = Instant.now(),
            items = listOf(orderItem),
            contact = contactId,
            total = total,
            status = "PENDING", // initial status
        )
    }

    @Test
    fun `should process successful payment and set status to PAYE`() {
        // Arrange
        val paymentGateway = MockPaymentGateway() // always returns true
        val orderStore = MockOrderStore()
        val service = OrderCheckoutService(paymentGateway, orderStore)
        val order = createTestOrder()

        // Act
        val processedOrder = service.processCheckout(order)

        // Assert
        assertEquals("PAYE", processedOrder.status)
        assertEquals(order.id, processedOrder.id)
        assertEquals(order.total, processedOrder.total)
        assertEquals(order.contact, processedOrder.contact)
        assertEquals(order.items, processedOrder.items)

        // Verify that the order was saved in the store
        val savedOrder = orderStore.findById(order.id)
        assertNotNull(savedOrder)
        assertEquals("PAYE", savedOrder!!.status)
    }

    @Test
    fun `should process failed payment and set status to FAILED`() {
        // Arrange
        val paymentGateway =
            object : PaymentGateway {
                override fun processPayment(amount: Int): Boolean = false
            }
        val orderStore = MockOrderStore()
        val service = OrderCheckoutService(paymentGateway, orderStore)
        val order = createTestOrder()

        // Act
        val processedOrder = service.processCheckout(order)

        // Assert
        assertEquals("FAILED", processedOrder.status)
        assertEquals(order.id, processedOrder.id)
        assertEquals(order.total, processedOrder.total)
        assertEquals(order.contact, processedOrder.contact)
        assertEquals(order.items, processedOrder.items)

        // Verify that the order was saved in the store
        val savedOrder = orderStore.findById(order.id)
        assertNotNull(savedOrder)
        assertEquals("FAILED", savedOrder!!.status)
    }
}
