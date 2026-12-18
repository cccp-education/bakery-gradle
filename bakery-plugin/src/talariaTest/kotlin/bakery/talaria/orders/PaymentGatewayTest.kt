package bakery.talaria.orders

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaymentGatewayTest {
    @Test
    fun `should be an interface`() {
        val gateway =
            object : PaymentGateway {
                override fun processPayment(amount: Int): Boolean = true
            }
        assertTrue(gateway.processPayment(100))
    }
}

class MockPaymentGatewayTest {
    @Test
    fun `should always return true for processPayment`() {
        val gateway = MockPaymentGateway()
        assertTrue(gateway.processPayment(0))
        assertTrue(gateway.processPayment(60))
        assertTrue(gateway.processPayment(420))
        assertTrue(gateway.processPayment(1000))
    }
}
