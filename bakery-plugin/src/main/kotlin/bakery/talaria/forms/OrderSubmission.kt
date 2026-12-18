package bakery.talaria.forms

/** An order (checkout) form submission captured from the sales tunnel. */
data class OrderSubmission(
    val fullName: String,
    val email: String,
    val phone: String,
    val honeypot: String = "",
)
