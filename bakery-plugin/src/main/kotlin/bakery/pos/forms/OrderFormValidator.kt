package bakery.pos.forms

/**
 * Pure client-side rule set mirroring the ui2 checkout validation:
 * the buyer must be identifiable by at least one contact (email OR phone)
 * for sale tracking — no authenticated zone exists. fullName is required,
 * email shape is checked when present, phone accepts a national 10-15 digit
 * or an E.164 number (dial-code selector output). Honeypot content is ignored
 * here — the [OrderFormSubmissionService] handles it separately.
 */
public object OrderFormValidator {
    private val EMAIL_PATTERN = Regex("^\\S+@\\S+\\.\\S+$")

    public fun errors(submission: OrderSubmission): List<FormError> {
        val errors = mutableListOf<FormError>()

        if (submission.fullName.isBlank()) {
            errors += FormError.Field("fullName")
        }
        val email = submission.email.trim()
        val phone = submission.phone.trim()
        if (email.isEmpty() && phone.isEmpty()) {
            errors += FormError.Field("email")
            errors += FormError.Field("phone")
        } else {
            if (email.isNotEmpty() && !EMAIL_PATTERN.matches(email)) {
                errors += FormError.Field("email")
            }
            if (phone.isNotEmpty() && !PhoneNumber.isValid(phone)) {
                errors += FormError.Field("phone")
            }
        }
        return errors
    }

    public fun isValid(submission: OrderSubmission): Boolean = errors(submission).isEmpty()
}
