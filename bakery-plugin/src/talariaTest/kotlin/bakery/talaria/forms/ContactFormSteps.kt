package bakery.talaria.forms

import io.cucumber.java8.En

class ContactFormSteps : En {
    private lateinit var service: FormSubmissionService
    private lateinit var email: MockEmailSender
    private lateinit var store: MockContactStore
    private var toSubmit: FormSubmission = valid()
    private var result: SubmissionResult? = null

    private fun valid() =
        FormSubmission(
            name = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
            message = "I cannot open the module 3 video.",
        )

    init {
        Given("a contact service with email and store mocks") {
            email = MockEmailSender()
            store = MockContactStore()
            service = FormSubmissionService(FormValidator, email, store)
            toSubmit = valid()
        }

        When("I submit a valid contact message") {
            result = service.submit(toSubmit)
        }

        When("I submit the contact message") {
            result = service.submit(toSubmit)
        }

        Given("the form is filled except email is {string}") { badEmail: String ->
            toSubmit = toSubmit.copy(email = badEmail)
        }

        Given("the form is filled with honeypot {string}") { honeypot: String ->
            toSubmit = toSubmit.copy(honeypot = honeypot)
        }

        Given("the form is filled with phone {string}") { phone: String ->
            toSubmit = toSubmit.copy(phone = phone)
        }

        Given("the email channel fails") {
            email.failNext()
        }

        Given("the store channel fails") {
            store.failNext()
        }

        Then("the email channel recorded the message") {
            assert(email.sent == listOf(toSubmit)) { "Expected 1 email, got ${email.sent}" }
        }

        Then("the store channel recorded the message") {
            assert(store.stored == listOf(toSubmit)) { "Expected 1 store record, got ${store.stored}" }
        }

        Then("the delivery succeeded") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.isSuccess) { "Expected delivered success, got $result" }
        }

        Then("the submission is delivered") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.isSuccess) { "Expected delivered success, got $result" }
        }

        Then("the channels recorded the normalised phone {string}") { expected: String ->
            assert(email.sent.single().phone == expected) {
                "Email channel phone ${email.sent.single().phone} != $expected"
            }
            assert(store.stored.single().phone == expected) {
                "Store channel phone ${store.stored.single().phone} != $expected"
            }
        }

        Then("the submission is rejected with field {string}") { field: String ->
            val rejected = result as? SubmissionResult.Rejected
            assert(rejected != null) { "Expected rejection, got $result" }
            val fields = rejected?.errors?.map { it.field }.orEmpty()
            assert(fields == listOf(field)) { "Expected only [$field], got $fields" }
        }

        Then("no channel recorded any message") {
            assert(email.sent.isEmpty()) { "Email channel recorded ${email.sent}" }
            assert(store.stored.isEmpty()) { "Store channel recorded ${store.stored}" }
        }

        Then("the submission is faked as success") {
            assert(result == SubmissionResult.HoneypotFake) { "Expected honeypot fake, got $result" }
        }

        Then("the submission is delivered without email") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.emailSent == false && delivered.stored) {
                "Expected delivered (no email, stored), got $result"
            }
        }

        Then("the submission is delivered with email") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.emailSent && delivered.stored == false) {
                "Expected delivered (email, no store), got $result"
            }
        }

        Then("the store channel rejected the message") {
            val delivered = result as? SubmissionResult.Delivered
            assert(delivered != null && delivered.stored == false) {
                "Expected store rejection, got $result"
            }
        }
    }
}
