package bakery.pos.forms

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A contact message as stored in the Firestore `contact_messages` collection
 * (EPIC T-PAYMENT, US-5).
 *
 * Mirror of the document written by `contact.js` (`name`, `email`, `phone`,
 * `message`, `created_at`, `user_agent`) — no `subject` (T-CONTACT-SUBJECT,
 * S-030). The Cloud Function `onContactMessage` reads it to build the
 * notification e-mail.
 */
public data class ContactMessage(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val message: String = "",
    val userAgent: String = "",
)

/**
 * The e-mail a new contact message produces (EPIC T-PAYMENT, US-5).
 *
 * It is a plain value: the transport (SMTP Gmail via nodemailer) is the caller's
 * concern, so the address/subject/body decisions stay pure and testable in
 * Cercle 1 — the twin of `functions/lib/contact.js`.
 */
public data class ContactNotification(
    val to: String,
    val fromName: String,
    val replyTo: String,
    val subject: String,
    val text: String,
)

/**
 * Builds the contact notification (EPIC T-PAYMENT, US-5).
 *
 * Reuses the reference pattern of `cheroliv.com/functions/index.js`
 * (`onContactMessage` → SMTP Gmail), but **parameterised** by the site name and
 * mailbox: a site deployment must never send a mail labelled or addressed
 * as another site. The function only decides the message; it never sends.
 */
public object ContactNotifier {
    public const val ANONYMOUS: String = "Anonyme"
    public const val PHONE_LABEL: String = "Téléphone"

    public fun build(
        message: ContactMessage,
        site: String,
        mailbox: String,
        receivedAt: Instant,
    ): ContactNotification {
        val name = message.name.trim().ifEmpty { ANONYMOUS }
        val email = message.email.trim()
        val phone = message.phone.trim()
        val body = message.message.trim()
        val userAgent = message.userAgent.trim()
        val received = RECEIVED_AT_FORMAT.format(receivedAt.atZone(ZoneId.of("Europe/Paris")))

        val text =
            buildString {
                append("Nouveau message depuis le formulaire de contact $site\n")
                append("------------------------------------------------------------\n")
                append("Nom      : $name\n")
                append("Email    : $email\n")
                if (phone.isNotEmpty()) {
                    append("$PHONE_LABEL: $phone\n")
                }
                append("\n")
                append("Message :\n$body\n")
                append("\n")
                if (userAgent.isNotEmpty()) {
                    append("User-Agent : $userAgent\n")
                }
                append("Reçu le    : $received")
            }

        return ContactNotification(
            to = mailbox,
            fromName = site,
            replyTo = email,
            subject = "[$site] Contact : $name",
            text = text,
        )
    }

    private val RECEIVED_AT_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
}
