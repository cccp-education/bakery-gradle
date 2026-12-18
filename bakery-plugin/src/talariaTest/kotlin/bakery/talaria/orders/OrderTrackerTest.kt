package bakery.talaria.orders

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class OrderTrackerTest {
    private val orders =
        listOf(
            sampleOrder(
                id = "TC-20260928-0001",
                email = "ada@example.com",
                phone = "",
            ),
            sampleOrder(
                id = "TC-20260928-0002",
                email = "",
                phone = "+33612345678",
            ),
            sampleOrder(
                id = "TC-20260928-0003",
                email = "grace@example.com",
                phone = "+33600000000",
            ),
        )

    private fun sampleOrder(
        id: String,
        email: String,
        phone: String,
    ) = CheckoutOrder(
        id = id,
        createdAt = Instant.parse("2026-09-28T10:00:00Z"),
        items =
            listOf(
                CheckoutOrderItem(
                    trainingId = "fpa",
                    trainingName = "Formateur Professionnel d'Adultes",
                    type = "module",
                    moduleIds = listOf("fpa-m1"),
                    moduleLabel = "1 modules FPA",
                    quantity = 1,
                    unitPrice = 60,
                ),
            ),
        total = 60,
        contact = CheckoutContact(fullName = "Ada Lovelace", email = email, phone = phone),
        status = CheckoutService.STATUS_PAID,
    )

    private fun found(result: TrackResult): List<CheckoutOrder> = (result as TrackResult.Found).orders

    @Test
    fun `an order is found by its TC id`() {
        val result = OrderTracker.find(orders, TrackQuery(orderId = "TC-20260928-0001"))

        assertThat(found(result).map { it.id }).containsExactly("TC-20260928-0001")
    }

    @Test
    fun `an order is found by email, case-insensitively`() {
        val result = OrderTracker.find(orders, TrackQuery(email = "  ADA@example.com "))

        assertThat(found(result).map { it.id }).containsExactly("TC-20260928-0001")
    }

    @Test
    fun `an order is found by phone`() {
        val result = OrderTracker.find(orders, TrackQuery(phone = "+33612345678"))

        assertThat(found(result).map { it.id }).containsExactly("TC-20260928-0002")
    }

    @Test
    fun `email and phone matches are merged without duplicates`() {
        val result =
            OrderTracker.find(
                orders,
                TrackQuery(email = "grace@example.com", phone = "+33600000000"),
            )

        assertThat(found(result).map { it.id }).containsExactly("TC-20260928-0003")
    }

    @Test
    fun `a contact matching several orders returns them all`() {
        val twoOrders =
            listOf(
                sampleOrder("TC-20260928-0001", "ada@example.com", "+33612345678"),
                sampleOrder("TC-20260928-0002", "ada@example.com", ""),
            )

        val result = OrderTracker.find(twoOrders, TrackQuery(email = "ada@example.com"))

        assertThat(found(result).map { it.id })
            .containsExactlyInAnyOrder("TC-20260928-0001", "TC-20260928-0002")
    }

    @Test
    fun `an id wins over the contact fields when both are supplied`() {
        val result =
            OrderTracker.find(
                orders,
                TrackQuery(orderId = "TC-20260928-0002", email = "ada@example.com"),
            )

        assertThat(found(result).map { it.id }).containsExactly("TC-20260928-0002")
    }

    @Test
    fun `an unknown id yields an empty result, not an error`() {
        val result = OrderTracker.find(orders, TrackQuery(orderId = "TC-20260928-9999"))

        assertThat(found(result)).isEmpty()
    }

    @Test
    fun `an unknown contact yields an empty result`() {
        val result = OrderTracker.find(orders, TrackQuery(email = "nobody@example.com"))

        assertThat(found(result)).isEmpty()
    }

    @Test
    fun `a query without any identifier is rejected`() {
        val result = OrderTracker.find(orders, TrackQuery())

        assertThat((result as TrackResult.Rejected).reason).isEqualTo(OrderTracker.MISSING_IDENTIFIER)
    }

    @Test
    fun `a blank identifier is treated as absent`() {
        val result = OrderTracker.find(orders, TrackQuery(orderId = "   ", email = "  ", phone = " "))

        assertThat((result as TrackResult.Rejected).reason).isEqualTo(OrderTracker.MISSING_IDENTIFIER)
    }

    @Test
    fun `the tracked order preserves the authoritative server fields`() {
        val result = OrderTracker.find(orders, TrackQuery(orderId = "TC-20260928-0001"))

        val order = found(result).single()
        assertThat(order.total).isEqualTo(60)
        assertThat(order.status).isEqualTo(CheckoutService.STATUS_PAID)
        assertThat(order.items.single().unitPrice).isEqualTo(60)
    }
}
