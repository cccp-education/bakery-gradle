package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class OrderFormValidatorTest {
    private val valid =
        OrderSubmission(
            fullName = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
        )

    @Test
    fun `accepts a fully valid order identified by email and phone`() {
        assertThat(OrderFormValidator.errors(valid)).isEmpty()
        assertThat(OrderFormValidator.isValid(valid)).isTrue
    }

    @Test
    fun `accepts an order identified by email only`() {
        val errors = OrderFormValidator.errors(valid.copy(phone = ""))

        assertThat(errors).isEmpty()
    }

    @Test
    fun `rejects an order with missing full name`() {
        assertThat(OrderFormValidator.errors(valid.copy(fullName = "  ")))
            .contains(FormError.Field("fullName"))
    }

    @Test
    fun `rejects an order with no contact at all`() {
        val errors = OrderFormValidator.errors(valid.copy(email = "", phone = ""))

        assertThat(errors.map { it.field }).containsExactly("email", "phone")
    }

    @Test
    fun `rejects a malformed email even when a phone is present`() {
        assertThat(OrderFormValidator.errors(valid.copy(email = "ada@localhost")))
            .contains(FormError.Field("email"))
        assertThat(OrderFormValidator.errors(valid.copy(email = "not-an-email")))
            .contains(FormError.Field("email"))
    }

    @Test
    fun `rejects a malformed phone`() {
        assertThat(OrderFormValidator.errors(valid.copy(phone = "12")))
            .contains(FormError.Field("phone"))
        assertThat(OrderFormValidator.errors(valid.copy(phone = "abcdef")))
            .contains(FormError.Field("phone"))
    }

    @Test
    fun `accepts the dial-code selector national formatting`() {
        assertThat(OrderFormValidator.errors(valid.copy(phone = "06 12 34 56 78"))).isEmpty()
    }

    @Test
    fun `accepts an E164 phone number as the sole contact`() {
        val errors = OrderFormValidator.errors(valid.copy(email = "", phone = "+33612345678"))

        assertThat(errors).isEmpty()
    }

    @Test
    fun `collects every invalid field at once`() {
        val errors = OrderFormValidator.errors(valid.copy(fullName = "", email = "", phone = ""))

        assertThat(errors.map { it.field })
            .containsExactlyInAnyOrder("fullName", "email", "phone")
    }

    @Test
    fun `ignores honeypot content during validation`() {
        val errors = OrderFormValidator.errors(valid.copy(honeypot = "I am a bot"))

        assertThat(errors).isEmpty()
    }
}
