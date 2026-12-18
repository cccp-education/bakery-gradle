package bakery.talaria.orders

/**
 * Shared state for the sales tunnel Cucumber scenarios.
 */
class SalesTunnelWorld {
    var paymentGateway: PaymentGateway? = null
    var orderStore: OrderStore? = null
    var checkoutService: OrderCheckoutService? = null
    var lastOrder: Order? = null
    var lastError: String? = null
}
