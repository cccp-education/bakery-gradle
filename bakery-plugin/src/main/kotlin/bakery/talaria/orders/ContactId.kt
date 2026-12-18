package bakery.talaria.orders

/**
 * Value object representing a contact identifier (email or phone).
 * At least one of email or phone must be provided.
 */
class ContactId(
    val email: String?,
    val phone: String?,
) {
    init {
        val emailProvided = email?.isNotBlank() == true
        val phoneProvided = phone?.isNotBlank() == true
        if (!emailProvided && !phoneProvided) {
            throw IllegalArgumentException("At least one of email or phone must be provided")
        }
    }

    /**
     * Returns the contact string (email if present, otherwise phone).
     */
    val contactString: String
        get() = email?.let { return@let it } ?: phone!!
}
