package bakery.talaria.orders

import io.cucumber.java8.En
import java.time.Instant

class SalesTunnelSteps(
    private val world: SalesTunnelWorld,
) : En {
    init {
        // Background steps
        Given("a mocked payment service") {
            world.paymentGateway = MockPaymentGateway()
        }

        Given("a mocked order store") {
            world.orderStore = MockOrderStore()
        }

        Given("an order checkout service") {
            world.checkoutService =
                OrderCheckoutService(
                    world.paymentGateway!!,
                    world.orderStore!!,
                )
        }

        // Scenario steps
        When("I place an order for {int} FPA module with email {string}") { qty: Int, email: String ->
            val orderItem =
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = qty,
                    unitPrice = 60,
                )
            val contactId = ContactId(email = email, phone = null)
            val order =
                Order(
                    id = "TC-${Instant.now().epochSecond}-${System.nanoTime()}",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = orderItem.totalPrice() * qty,
                    status = "PENDING",
                )
            world.lastOrder = world.checkoutService!!.processCheckout(order)
        }

        When("I place an order for {int} CDA module with phone {string}") { qty: Int, phone: String ->
            val orderItem =
                OrderItem(
                    trainingId = "cda",
                    trainingName = "Concepteur Développeur d'Applications",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Analyse · concepteur de formation",
                    quantity = qty,
                    unitPrice = 60,
                )
            val contactId = ContactId(email = null, phone = phone)
            val order =
                Order(
                    id = "TC-${Instant.now().epochSecond}-${System.nanoTime()}",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = orderItem.totalPrice() * qty,
                    status = "PENDING",
                )
            world.lastOrder = world.checkoutService!!.processCheckout(order)
        }

        When("I place an order for the FPA bundle with email {string} and phone {string}") { email: String, phone: String ->
            val orderItem =
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "bloc",
                    moduleIds = emptyList(),
                    moduleLabel = "Bloc complet FPA",
                    quantity = 1,
                    unitPrice = 420,
                )
            val contactId = ContactId(email = email, phone = phone)
            val order =
                Order(
                    id = "TC-${Instant.now().epochSecond}-${System.nanoTime()}",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = orderItem.totalPrice(),
                    status = "PENDING",
                )
            world.lastOrder = world.checkoutService!!.processCheckout(order)
        }

        When("I place an order for {int} FPA modules and {int} CDA module with email {string}") { fpaQty: Int, cdaQty: Int, email: String ->
            val fpaItem =
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = fpaQty,
                    unitPrice = 60,
                )
            val cdaItem =
                OrderItem(
                    trainingId = "cda",
                    trainingName = "Concepteur Développeur d'Applications",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Analyse · concepteur de formation",
                    quantity = cdaQty,
                    unitPrice = 60,
                )
            val contactId = ContactId(email = email, phone = null)
            val order =
                Order(
                    id = "TC-${Instant.now().epochSecond}-${System.nanoTime()}",
                    createdAt = Instant.now(),
                    items = listOf(fpaItem, cdaItem),
                    contact = contactId,
                    total = fpaItem.totalPrice() + cdaItem.totalPrice(),
                    status = "PENDING",
                )
            world.lastOrder = world.checkoutService!!.processCheckout(order)
        }

        When("I place an order for {int} FPA module without email nor phone") { qty: Int ->
            val orderItem =
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = qty,
                    unitPrice = 60,
                )
            // We expect this to fail, so we'll catch the exception and set the error
            try {
                val contactId = ContactId(email = null, phone = null)
                val order =
                    Order(
                        id = "TC-${Instant.now().epochSecond}-${System.nanoTime()}",
                        createdAt = Instant.now(),
                        items = listOf(orderItem),
                        contact = contactId,
                        total = orderItem.totalPrice() * qty,
                        status = "PENDING",
                    )
                world.lastOrder = world.checkoutService!!.processCheckout(order)
            } catch (e: IllegalArgumentException) {
                world.lastError = e.message
            }
        }

        Then("the payment is processed successfully") {
            assert(world.lastOrder != null) { "Order should not be null" }
            assert(world.lastOrder!!.status == "PAYE") { "Expected status PAYE, got ${world.lastOrder!!.status}" }
        }

        Then("the payment is not processed") {
            assert(world.lastOrder == null) { "Order should be null when contact is missing" }
            assert(world.lastError != null) { "Error should be set when contact is missing" }
            assert(world.lastError!! == "At least one of email or phone must be provided") {
                "Expected error message about missing contact, got ${world.lastError}"
            }
        }

        Then("the order is recorded with status {string}") { expectedStatus: String ->
            assert(world.lastOrder != null) { "Order should not be null" }
            assert(world.lastOrder!!.status == expectedStatus) {
                "Expected status $expectedStatus, got ${world.lastOrder!!.status}"
            }
        }

        Then("I can retrieve the order by its identifier") {
            assert(world.lastOrder != null) { "Order should not be null" }
            val retrieved = world.orderStore!!.findById(world.lastOrder!!.id)
            assert(retrieved != null) { "Order should be found in the store" }
            assert(retrieved!!.id == world.lastOrder!!.id) { "Retrieved order id should match" }
            assert(retrieved!!.status == world.lastOrder!!.status) {
                "Retrieved order status should match: expected ${world.lastOrder!!.status}, got ${retrieved!!.status}"
            }
        }

        Then("the order is not recorded") {
            // In the case of missing contact, we don't set world.lastOrder (it remains null from the try-catch? Actually, we set it to null in the catch? No, we don't set it at all).
            // But note: the background is run before each scenario, so the mock store is new for each scenario.
            // Therefore, if we didn't save an order (because of the exception), the store should be empty.
            assert(world.orderStore!!.findAll().isEmpty()) {
                "Order store should be empty when order is not recorded, but found ${world.orderStore!!.findAll().size} orders"
            }
        }

        Then("an error is returned indicating that contact is required") {
            assert(world.lastError != null) { "Error should be set" }
            assert(world.lastError!! == "At least one of email or phone must be provided") {
                "Expected error message about missing contact, got ${world.lastError}"
            }
        }
    }
}
