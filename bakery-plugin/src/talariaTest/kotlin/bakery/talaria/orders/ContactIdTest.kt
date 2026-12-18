package bakery.talaria.orders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ContactIdTest {
    @Test
    fun `should create contactId with email only`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        assertEquals("test@example.com", contactId.email)
        assertNull(contactId.phone)
    }

    @Test
    fun `should create contactId with phone only`() {
        val contactId = ContactId(email = null, phone = "0123456789")
        assertNull(contactId.email)
        assertEquals("0123456789", contactId.phone)
    }

    @Test
    fun `should create contactId with both email and phone`() {
        val contactId = ContactId(email = "test@example.com", phone = "0123456789")
        assertEquals("test@example.com", contactId.email)
        assertEquals("0123456789", contactId.phone)
    }

    @Test
    fun `should throw exception when both email and phone are null`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                ContactId(email = null, phone = null)
            }
        assertEquals("At least one of email or phone must be provided", exception.message)
    }

    @Test
    fun `should throw exception when both email and phone are empty strings`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                ContactId(email = "", phone = "")
            }
        assertEquals("At least one of email or phone must be provided", exception.message)
    }

    @Test
    fun `should return email as contact string when email is present`() {
        val contactId = ContactId(email = "test@example.com", phone = "0123456789")
        assertEquals("test@example.com", contactId.contactString)
    }

    @Test
    fun `should return phone as contact string when only phone is present`() {
        val contactId = ContactId(email = null, phone = "0123456789")
        assertEquals("0123456789", contactId.contactString)
    }

    @Test
    fun `should return email as contact string when email is present and phone is empty`() {
        val contactId = ContactId(email = "test@example.com", phone = "")
        assertEquals("test@example.com", contactId.contactString)
    }
}
