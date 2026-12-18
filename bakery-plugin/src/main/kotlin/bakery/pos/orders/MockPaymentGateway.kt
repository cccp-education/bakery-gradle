package bakery.pos.orders

/**
 * Mock implementation of PaymentGateway that always returns true (payment successful).
 */
class MockPaymentGateway : PaymentGateway {
    override fun processPayment(amount: Int): Boolean = true
}
