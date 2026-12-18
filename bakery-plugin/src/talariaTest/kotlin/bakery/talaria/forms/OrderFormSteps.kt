package bakery.talaria.forms

import io.cucumber.java8.En

class OrderFormSteps : En {
    private lateinit var service: OrderFormSubmissionService
    private lateinit var email: MockOrderEmailSender
    private lateinit var store: MockOrderStore
    private var toSubmit: OrderSubmission = valid()
    private var result: SubmissionResult? = null

    private fun valid() =
        OrderSubmission(
            fullName = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
        )

    init {
        Given("an order service with email and order store mocks") {
            email = MockOrderEmailSender()
            store = MockOrderStore()
            service = OrderFormSubmissionService(OrderFormValidator, email, store)
            toSubmit = valid()
        }

        When("I submit a valid order identified by email") {
            toSubmit = valid()
            result = service.submit(toSubmit)
        }

        When("I submit the order") {
            result = service.submit(toSubmit)
        }

        Given("the order is filled with phone only {string}") { phone: String ->
            toSubmit = toSubmit.copy(email = "", phone = phone)
        }

        Given("the order is filled without email and without phone") {
            toSubmit = toSubmit.copy(email = "", phone = "")
        }

        Given("the order is filled with honeypot {string}") { honeypot: String ->
            toSubmit = toSubmit.copy(honeypot = honeypot)
        }

        Given("the order email channel fails") {
            email.failNext()
        }

        Given("the order store channel fails") {
            store.failNext()
        }

        Then("the order email channel recorded the order") {
            assert(email.sent == listOf(toSubmit)) { "Expected 1 order email, got ${email.sent}" }
        }

        Then("the order store channel recorded the order") {
            assert(store.stored == listOf(toSubmit)) { "Expected 1 store record, got ${store.stored}" }
        }

        Then("the order submission delivered successfully") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.isSuccess) { "Expected delivered success, got $result" }
        }

        Then("the order submission is rejected with fields {string} and {string}") { first: String, second: String ->
            val rejected = result as? SubmissionResult.Rejected
            assert(rejected != null) { "Expected rejection, got $result" }
            val fields = rejected?.errors?.map { it.field }.orEmpty()
            assert(fields == listOf(first, second)) { "Expected only [$first, $second], got $fields" }
        }

        Then("no order channel recorded any order") {
            assert(email.sent.isEmpty()) { "Email channel recorded ${email.sent}" }
            assert(store.stored.isEmpty()) { "Store channel recorded ${store.stored}" }
        }

        Then("the order submission is faked as success") {
            assert(result == SubmissionResult.HoneypotFake) { "Expected honeypot fake, got $result" }
        }

        Then("the order submission is delivered without email") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.emailSent == false && delivered.stored) {
                "Expected delivered (no email, stored), got $result"
            }
        }

        Then("the order submission is delivered with email") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.emailSent && delivered.stored == false) {
                "Expected delivered (email, no store), got $result"
            }
        }

        Then("the order store channel rejected the order") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.stored == false) {
                "Expected store rejection, got $result"
            }
        }
    }
}
