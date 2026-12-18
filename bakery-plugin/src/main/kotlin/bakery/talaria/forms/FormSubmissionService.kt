package bakery.talaria.forms

/**
 * Orchestrates a form submission against the shared plumbing: validation,
 * honey-pot guard and resilient dual-channel delivery (email + store).
 * Real backend behaviors are faked by in-memory [FormChannel] mocks.
 */
class FormSubmissionService(
    private val validator: FormValidator = FormValidator,
    private val emailSender: FormChannel<FormSubmission>,
    private val contactStore: FormChannel<FormSubmission>,
) {
    fun submit(submission: FormSubmission): SubmissionResult {
        if (submission.honeypot.isNotBlank()) {
            return SubmissionResult.HoneypotFake
        }

        val errors = validator.errors(submission)
        if (errors.isNotEmpty()) {
            return SubmissionResult.Rejected(errors)
        }

        val normalised = submission.copy(phone = PhoneNumber.normalize(submission.phone))

        val emailSent = emailSender.submit(normalised)
        val stored = contactStore.submit(normalised)
        return SubmissionResult.Delivered(emailSent = emailSent, stored = stored)
    }
}
