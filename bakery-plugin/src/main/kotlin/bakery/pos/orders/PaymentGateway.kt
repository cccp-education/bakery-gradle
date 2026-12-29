package bakery.pos.orders

/**
 * Port for processing payments.
 */
public interface PaymentGateway {
    /**
     * Processes a payment of the given amount in euros.
     * @param amount the amount in euros
     * @return true if the payment was successful, false otherwise
     */
    public fun processPayment(amount: Int): Boolean
}
