package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FormValidatorTest {
    private val valid =
        FormSubmission(
            name = "Ada Lovelace",
            email = "ada@example.com",
            phone = "0612345678",
            message = "I cannot open the module 3 video.",
        )

    @Test
    fun `accepts a fully valid submission`() {
        assertThat(FormValidator.errors(valid)).isEmpty()
        assertThat(FormValidator.isValid(valid)).isTrue
    }

    @Test
    fun `rejects submission with missing name`() {
        val errors = FormValidator.errors(valid.copy(name = "  "))

        assertThat(errors).contains(FormError.Field("name"))
    }

    @Test
    fun `rejects submission with malformed email`() {
        assertThat(FormValidator.errors(valid.copy(email = "ada@localhost")))
            .contains(FormError.Field("email"))
        assertThat(FormValidator.errors(valid.copy(email = "not-an-email")))
            .contains(FormError.Field("email"))
        assertThat(FormValidator.errors(valid.copy(email = "")))
            .contains(FormError.Field("email"))
    }

    @Test
    fun `accepts blank phone but rejects malformed phone`() {
        assertThat(FormValidator.errors(valid.copy(phone = ""))).isEmpty()

        assertThat(FormValidator.errors(valid.copy(phone = "123456789")))
            .contains(FormError.Field("phone"))
        assertThat(FormValidator.errors(valid.copy(phone = "abcdef")))
            .contains(FormError.Field("phone"))
    }

    @Test
    fun `accepts the dial-code selector national formatting`() {
        assertThat(FormValidator.errors(valid.copy(phone = "06 12 34 56 78"))).isEmpty()
        assertThat(FormValidator.errors(valid.copy(phone = "06.12.34.56.78"))).isEmpty()
    }

    @Test
    fun `accepts an E164 international phone number`() {
        assertThat(FormValidator.errors(valid.copy(phone = "+33612345678"))).isEmpty()
        assertThat(FormValidator.errors(valid.copy(phone = "+33 6 12 34 56 78"))).isEmpty()
        assertThat(FormValidator.errors(valid.copy(phone = "+14155552671"))).isEmpty()
    }

    @Test
    fun `rejects message shorter than 10 characters`() {
        assertThat(FormValidator.errors(valid.copy(message = "too short")))
            .contains(FormError.Field("message"))
    }

    @Test
    fun `collects every invalid field at once`() {
        val errors =
            FormValidator.errors(
                valid.copy(name = "", email = "bad", message = "short"),
            )

        assertThat(errors.map { it.field })
            .containsExactlyInAnyOrder("name", "email", "message")
    }

    @Test
    fun `ignores honeypot content during validation`() {
        val errors = FormValidator.errors(valid.copy(honeypot = "I am a bot"))

        assertThat(errors).isEmpty()
    }
}
