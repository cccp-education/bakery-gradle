package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FormSubmissionServiceTest {
    private val valid =
        FormSubmission(
            name = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
            message = "I cannot open the module 3 video.",
        )

    private fun service(
        emailSender: FormChannel<FormSubmission>,
        contactStore: FormChannel<FormSubmission>,
    ) = FormSubmissionService(FormValidator, emailSender, contactStore)

    @Test
    fun `successful submission hits both channels`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        val result = service.submit(valid)

        assertThat(result).isInstanceOf(SubmissionResult.Delivered::class.java)
        result as SubmissionResult.Delivered
        assertThat(result.emailSent).isTrue
        assertThat(result.stored).isTrue
        assertThat(email.sent).containsExactly(valid)
        assertThat(store.stored).hasSize(1)
    }

    @Test
    fun `rejects invalid submission without touching channels`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        val result = service.submit(valid.copy(email = "not-an-email"))

        assertThat(result).isInstanceOf(SubmissionResult.Rejected::class.java)
        result as SubmissionResult.Rejected
        assertThat(result.errors.map { it.field }).containsExactly("email")
        assertThat(email.sent).isEmpty()
        assertThat(store.stored).isEmpty()
    }

    @Test
    fun `honeypot submission fakes success and records nothing`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        val result = service.submit(valid.copy(honeypot = "spam"))

        assertThat(result).isEqualTo(SubmissionResult.HoneypotFake)
        assertThat(email.sent).isEmpty()
        assertThat(store.stored).isEmpty()
    }

    @Test
    fun `email failure alone still counts as delivered via store`() {
        val email = MockEmailSender(shouldFail = true)
        val store = MockContactStore()
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.emailSent).isFalse
        assertThat(result.stored).isTrue
        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `store failure alone still counts as delivered via email`() {
        val email = MockEmailSender()
        val store = MockContactStore(shouldFail = true)
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.emailSent).isTrue
        assertThat(result.stored).isFalse
        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `both channels failing results in failure`() {
        val email = MockEmailSender(shouldFail = true)
        val store = MockContactStore(shouldFail = true)
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.isSuccess).isFalse
        assertThat(email.sent).hasSize(1)
        assertThat(store.stored).hasSize(1)
    }

    @Test
    fun `mock store persists submissions in insertion order`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        service.submit(valid)
        service.submit(valid.copy(email = "second@example.com"))

        assertThat(store.stored.map { it.email }).containsExactly(
            "ada@example.com",
            "second@example.com",
        )
    }

    @Test
    fun `channels receive the normalised phone`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        service.submit(valid.copy(phone = "06 12 34 56 78"))

        assertThat(email.sent.single().phone).isEqualTo("0612345678")
        assertThat(store.stored.single().phone).isEqualTo("0612345678")
    }

    @Test
    fun `channels receive the E164 phone normalised`() {
        val email = MockEmailSender()
        val store = MockContactStore()
        val service = service(email, store)

        service.submit(valid.copy(phone = "+33 6 12 34 56 78"))

        assertThat(email.sent.single().phone).isEqualTo("+33612345678")
    }
}
