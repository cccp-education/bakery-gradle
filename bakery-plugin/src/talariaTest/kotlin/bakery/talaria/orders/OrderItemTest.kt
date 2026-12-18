package bakery.talaria.orders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OrderItemTest {
    @Test
    fun `should create module order item`() {
        val item =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "module",
                moduleIds = listOf("m01"),
                moduleLabel = "Positionnement · concepteur de formation",
                quantity = 2,
                unitPrice = 60,
            )
        assertEquals("fpa", item.trainingId)
        assertEquals("Formateur Professionnel d'Adultes", item.trainingName)
        assertEquals("module", item.type)
        assertEquals(listOf("m01"), item.moduleIds)
        assertEquals("Positionnement · concepteur de formation", item.moduleLabel)
        assertEquals(2, item.quantity)
        assertEquals(60, item.unitPrice)
        assertEquals(120, item.totalPrice())
    }

    @Test
    fun `should create bloc order item`() {
        val item =
            OrderItem(
                trainingId = "fpa",
                trainingName = "Formateur Professionnel d'Adultes",
                type = "bloc",
                moduleIds = emptyList(),
                moduleLabel = "Bloc complet FPA",
                quantity = 1,
                unitPrice = 420,
            )
        assertEquals("fpa", item.trainingId)
        assertEquals("Formateur Professionnel d'Adultes", item.trainingName)
        assertEquals("bloc", item.type)
        assertTrue(item.moduleIds.isEmpty())
        assertEquals("Bloc complet FPA", item.moduleLabel)
        assertEquals(1, item.quantity)
        assertEquals(420, item.unitPrice)
        assertEquals(420, item.totalPrice())
    }

    @Test
    fun `should throw exception when trainingId is blank`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 1,
                    unitPrice = 60,
                )
            }
        assertEquals("trainingId must not be blank", exception.message)
    }

    @Test
    fun `should throw exception when trainingName is blank`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 1,
                    unitPrice = 60,
                )
            }
    }

    @Test
    fun `should throw exception when type is invalid`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "invalid",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 1,
                    unitPrice = 60,
                )
            }
        assertEquals("type must be either 'module' or 'bloc'", exception.message)
    }

    @Test
    fun `should throw exception when moduleIds is empty for module type`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = emptyList(),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 1,
                    unitPrice = 60,
                )
            }
        assertEquals("moduleIds must not be empty for module type", exception.message)
    }

    @Test
    fun `should throw exception when moduleLabel is blank for module type`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "",
                    quantity = 1,
                    unitPrice = 60,
                )
            }
        assertEquals("moduleLabel must not be blank for module type", exception.message)
    }

    @Test
    fun `should throw exception when moduleIds is not empty for bloc type`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "bloc",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Bloc complet FPA",
                    quantity = 1,
                    unitPrice = 420,
                )
            }
        assertEquals("moduleIds must be empty for bloc type", exception.message)
    }

    @Test
    fun `should throw exception when moduleLabel is blank for bloc type`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "bloc",
                    moduleIds = emptyList(),
                    moduleLabel = "",
                    quantity = 1,
                    unitPrice = 420,
                )
            }
        assertEquals("moduleLabel must not be blank for bloc type", exception.message)
    }

    @Test
    fun `should throw exception when quantity is less than 1`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 0,
                    unitPrice = 60,
                )
            }
        assertEquals("quantity must be >= 1", exception.message)
    }

    @Test
    fun `should throw exception when unitPrice is negative`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                OrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("m01"),
                    moduleLabel = "Positionnement · concepteur de formation",
                    quantity = 1,
                    unitPrice = -1,
                )
            }
        assertEquals("unitPrice must be >= 0", exception.message)
    }
}
