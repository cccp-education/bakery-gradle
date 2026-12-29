package bakery.pos.forms

/**
 * Orchestrates an order (checkout) submission against the shared plumbing:
 * validation, honey-pot guard and resilient dual-channel delivery
 * (order confirmation email + order store). Real backend behaviors are
 * faked by in-memory [FormChannel] mocks — the [OrderFormSubmissionService]
 * mirrors [FormSubmissionService] for the sales-tunnel payload.
 */
public class OrderFormSubmissionService(
    private val validator: OrderFormValidator = OrderFormValidator,
    private val emailSender: FormChannel<OrderSubmission>,
    private val orderStore: FormChannel<OrderSubmission>,
) {
    public fun submit(submission: OrderSubmission): SubmissionResult {
        if (submission.honeypot.isNotBlank()) {
            return SubmissionResult.HoneypotFake
        }

        val errors = validator.errors(submission)
        if (errors.isNotEmpty()) {
            return SubmissionResult.Rejected(errors)
        }

        val normalised = submission.copy(phone = PhoneNumber.normalize(submission.phone))

        val emailSent = emailSender.submit(normalised)
        val stored = orderStore.submit(normalised)
        return SubmissionResult.Delivered(emailSent = emailSent, stored = stored)
    }
}
