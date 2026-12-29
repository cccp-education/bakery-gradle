package bakery.pos.forms

/** A contact form submission captured from the support/contact form. */
public data class FormSubmission(
    val name: String,
    val email: String,
    val phone: String = "",
    val message: String,
    val honeypot: String = "",
)
