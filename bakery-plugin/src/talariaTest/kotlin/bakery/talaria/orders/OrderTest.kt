package bakery.talaria.orders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.Instant

class OrderTest {
    @Test
    fun `should create order`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 2,
                unitPrice = 60,
            )
        val order =
            Order(
                id = "TC-20260913-0001",
                createdAt = Instant.now(),
                items = listOf(orderItem),
                contact = contactId,
                total = 120,
                status = "PAYE",
            )
        assertEquals("TC-20260913-0001", order.id)
        assertNotNull(order.createdAt)
        assertEquals(1, order.items.size)
        assertEquals(orderItem, order.items[0])
        assertEquals(contactId, order.contact)
        assertEquals(120, order.total)
        assertEquals("PAYE", order.status)
        assertEquals(120, order.calculatedTotal())
    }

    @Test
    fun `should throw exception when id is blank`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 1,
                unitPrice = 60,
            )
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Order(
                    id = "",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = 60,
                    status = "PAYE",
                )
            }
        assertEquals("id must not be blank", exception.message)
    }

    @Test
    fun `should throw exception when items is empty`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Order(
                    id = "TC-20260913-0001",
                    createdAt = Instant.now(),
                    items = emptyList(),
                    contact = contactId,
                    total = 0,
                    status = "PAYE",
                )
            }
        assertEquals("items must not be empty", exception.message)
    }

    @Test
    fun `should throw exception when total is negative`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 1,
                unitPrice = 60,
            )
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Order(
                    id = "TC-20260913-0001",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = -1,
                    status = "PAYE",
                )
            }
        assertEquals("total must be >= 0", exception.message)
    }

    @Test
    fun `should throw exception when status is blank`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 1,
                unitPrice = 60,
            )
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Order(
                    id = "TC-20260913-0001",
                    createdAt = Instant.now(),
                    items = listOf(orderItem),
                    contact = contactId,
                    total = 60,
                    status = "",
                )
            }
        assertEquals("status must not be blank", exception.message)
    }

    @Test
    fun `calculatedTotal should match total when items are correct`() {
        val contactId = ContactId(email = "test@example.com", phone = null)
        val orderItem1 =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 2,
                unitPrice = 60,
            )
        val orderItem2 =
            OrderItem(
                trainingId = "cda",
                trainingName = "Concepteur Développeur d'Applications",
                type = "bloc",
                moduleIds = emptyList(),
                moduleLabel = "Bloc complet CDA",
                quantity = 1,
                unitPrice = 420,
            )
        val order =
            Order(
                id = "TC-20260913-0002",
                createdAt = Instant.now(),
                items = listOf(orderItem1, orderItem2),
                contact = contactId,
                total = (2 * 60) + 420, // 120 + 420 = 540
                status = "PAYE",
            )
        assertEquals(540, order.total)
        assertEquals(540, order.calculatedTotal())
    }
}
