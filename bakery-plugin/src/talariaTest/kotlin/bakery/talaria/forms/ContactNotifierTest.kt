package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class ContactNotifierTest {
    private val receivedAt = Instant.parse("2026-09-28T18:00:00Z")

    @Test
    fun `the notification targets the site mailbox and replies to the visitor`() {
        val message =
            ContactMessage(
                name = "Ada Lovelace",
                email = "ada@example.com",
                phone = "+33612345678",
                message = "Bonjour, je souhaite des informations sur la formation FPA.",
                userAgent = "Mozilla/5.0",
            )

        val notification = ContactNotifier.build(message, "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.to).isEqualTo("contact@talaria.school")
        assertThat(notification.replyTo).isEqualTo("ada@example.com")
    }

    @Test
    fun `the subject names the site and the sender`() {
        val notification = ContactNotifier.build(sampleMessage(), "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.subject).isEqualTo("[talaria.school] Contact : Ada Lovelace")
    }

    @Test
    fun `an anonymous sender is labelled instead of leaving a blank subject`() {
        val notification =
            ContactNotifier.build(
                sampleMessage(name = "   "),
                "talaria.school",
                "contact@talaria.school",
                receivedAt,
            )

        assertThat(notification.subject).isEqualTo("[talaria.school] Contact : ${ContactNotifier.ANONYMOUS}")
    }

    @Test
    fun `the body carries every field of the message`() {
        val notification = ContactNotifier.build(sampleMessage(), "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.text)
            .contains("Ada Lovelace")
            .contains("ada@example.com")
            .contains("+33612345678")
            .contains("Bonjour, je souhaite des informations sur la formation FPA.")
            .contains("talaria.school")
    }

    @Test
    fun `the body omits an absent phone rather than printing an empty label`() {
        val notification =
            ContactNotifier.build(
                sampleMessage(phone = ""),
                "talaria.school",
                "contact@talaria.school",
                receivedAt,
            )

        assertThat(notification.text).doesNotContain(ContactNotifier.PHONE_LABEL)
    }

    @Test
    fun `the sender label is the site, never the reference site`() {
        val notification = ContactNotifier.build(sampleMessage(), "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.fromName).isEqualTo("talaria.school")
        assertThat(notification.text).doesNotContain("cheroliv")
    }

    @Test
    fun `the body states when the message was received`() {
        val notification = ContactNotifier.build(sampleMessage(), "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.text).contains("2026")
    }

    @Test
    fun `a message without a body is still notifiable`() {
        val notification =
            ContactNotifier.build(
                sampleMessage(message = "  "),
                "talaria.school",
                "contact@talaria.school",
                receivedAt,
            )

        assertThat(notification.text).isNotBlank()
        assertThat(notification.subject).isNotBlank()
    }

    @Test
    fun `the notifier never leaks the recipient address into the reply-to`() {
        val notification = ContactNotifier.build(sampleMessage(), "talaria.school", "contact@talaria.school", receivedAt)

        assertThat(notification.replyTo).isNotEqualTo(notification.to)
    }

    private fun sampleMessage(
        name: String = "Ada Lovelace",
        email: String = "ada@example.com",
        phone: String = "+33612345678",
        message: String = "Bonjour, je souhaite des informations sur la formation FPA.",
    ) = ContactMessage(
        name = name,
        email = email,
        phone = phone,
        message = message,
        userAgent = "Mozilla/5.0",
    )
}
