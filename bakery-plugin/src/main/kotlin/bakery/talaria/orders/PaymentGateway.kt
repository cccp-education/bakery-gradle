package bakery.talaria.orders

/**
 * Port for processing payments.
 */
interface PaymentGateway {
    /**
     * Processes a payment of the given amount in euros.
     * @param amount the amount in euros
     * @return true if the payment was successful, false otherwise
     */
    fun processPayment(amount: Int): Boolean
}
