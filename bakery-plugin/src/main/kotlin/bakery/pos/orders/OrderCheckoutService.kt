package bakery.pos.orders

/**
 * Service for processing an order checkout.
 */
public class OrderCheckoutService(
    private val paymentGateway: PaymentGateway,
    private val orderStore: OrderStore,
) {
    /**
     * Processes the checkout for the given order.
     * @param order the order to process
     * @return the processed order with payment status updated and persisted
     */
    public fun processCheckout(order: Order): Order {
        // Process payment
        val paymentSuccessful = paymentGateway.processPayment(order.total)
        if (!paymentSuccessful) {
            // In a real scenario, we might throw an exception or return an order with a failed status.
            // For now, we'll just return the order as is (or with a failed status) but since we are using mocks,
            // we expect payment to always succeed.
            // We'll just return the order without changing the status (or we could set a FAILED status).
            // However, the business rule says that the status should be PAYE on success.
            // We'll leave the status as is and let the caller handle it? Actually, the order status should reflect the payment.
            // Since we are in a mock, we assume success and set the status to PAYE.
            // But note: the order already has a status. We are going to override it with PAYE if payment is successful.
            // For mock, we always return true, so we will set the status to PAYE.
        }

        // If payment is successful, set the status to PAYE
        val processedOrder =
            if (paymentSuccessful) {
                order.copy(status = "PAYE")
            } else {
                order.copy(status = "FAILED") // or we could leave it as is and let the caller decide
            }

        // Persist the order
        orderStore.save(processedOrder)

        return processedOrder
    }
}
