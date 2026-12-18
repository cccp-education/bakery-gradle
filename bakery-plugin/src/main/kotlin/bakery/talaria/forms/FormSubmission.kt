package bakery.talaria.forms

/** A contact form submission captured from the support/contact form. */
data class FormSubmission(
    val name: String,
    val email: String,
    val phone: String = "",
    val message: String,
    val honeypot: String = "",
)
