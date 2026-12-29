package bakery.pos.forms

/** Validation failure bound to a form field. */
public sealed interface FormError {
    public val field: String

    public data class Field(
        override val field: String,
    ) : FormError
}

/**
 * Pure client-side rule set mirroring cheroliv.com contact form validation:
 * name non-blank, email shape, optional phone (national 10-15 digits or E.164),
 * message >= 10 chars. The subject field was dropped from the site contact
 * form (free text that routes nothing) — see EPIC T-CONTACT-SUBJECT. Honeypot
 * content is ignored here — the [FormSubmissionService] handles it separately.
 */
public object FormValidator {
    private val EMAIL_PATTERN = Regex("^\\S+@\\S+\\.\\S+$")

    public fun errors(submission: FormSubmission): List<FormError> {
        val errors = mutableListOf<FormError>()

        if (submission.name.isBlank()) {
            errors += FormError.Field("name")
        }
        if (!EMAIL_PATTERN.matches(submission.email.trim())) {
            errors += FormError.Field("email")
        }
        val phone = submission.phone.trim()
        if (phone.isNotEmpty() && !PhoneNumber.isValid(phone)) {
            errors += FormError.Field("phone")
        }
        if (submission.message.trim().length < 10) {
            errors += FormError.Field("message")
        }
        return errors
    }

    public fun isValid(submission: FormSubmission): Boolean = errors(submission).isEmpty()
}
