package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class OrderFormSubmissionServiceTest {
    private val valid =
        OrderSubmission(
            fullName = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
        )

    private fun service(
        emailSender: FormChannel<OrderSubmission>,
        orderStore: FormChannel<OrderSubmission>,
    ) = OrderFormSubmissionService(OrderFormValidator, emailSender, orderStore)

    @Test
    fun `successful order hits both channels`() {
        val email = MockOrderEmailSender()
        val store = MockOrderStore()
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
    fun `rejects an order with no contact without touching channels`() {
        val email = MockOrderEmailSender()
        val store = MockOrderStore()
        val service = service(email, store)

        val result = service.submit(valid.copy(email = "", phone = ""))

        assertThat(result).isInstanceOf(SubmissionResult.Rejected::class.java)
        result as SubmissionResult.Rejected
        assertThat(result.errors.map { it.field }).containsExactly("email", "phone")
        assertThat(email.sent).isEmpty()
        assertThat(store.stored).isEmpty()
    }

    @Test
    fun `honeypot order fakes success and records nothing`() {
        val email = MockOrderEmailSender()
        val store = MockOrderStore()
        val service = service(email, store)

        val result = service.submit(valid.copy(honeypot = "spam"))

        assertThat(result).isEqualTo(SubmissionResult.HoneypotFake)
        assertThat(email.sent).isEmpty()
        assertThat(store.stored).isEmpty()
    }

    @Test
    fun `order email failure alone still counts as delivered via store`() {
        val email = MockOrderEmailSender(shouldFail = true)
        val store = MockOrderStore()
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.emailSent).isFalse
        assertThat(result.stored).isTrue
        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `order store failure alone still counts as delivered via email`() {
        val email = MockOrderEmailSender()
        val store = MockOrderStore(shouldFail = true)
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.emailSent).isTrue
        assertThat(result.stored).isFalse
        assertThat(result.isSuccess).isTrue
    }

    @Test
    fun `both order channels failing results in failure`() {
        val email = MockOrderEmailSender(shouldFail = true)
        val store = MockOrderStore(shouldFail = true)
        val service = service(email, store)

        val result = service.submit(valid)

        result as SubmissionResult.Delivered
        assertThat(result.isSuccess).isFalse
        assertThat(email.sent).hasSize(1)
        assertThat(store.stored).hasSize(1)
    }

    @Test
    fun `order store persists orders in insertion order`() {
        val email = MockOrderEmailSender()
        val store = MockOrderStore()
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
        val email = MockOrderEmailSender()
        val store = MockOrderStore()
        val service = service(email, store)

        service.submit(valid.copy(email = "", phone = "06 12 34 56 78"))

        assertThat(store.stored.single().phone).isEqualTo("0612345678")
    }
}
