package bakery.pos.orders

import bakery.pos.deploy.PosSiteData
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class CheckoutServiceTest {
    private val generatedId = "TC-20260928-0001"
    private val fixedClock = Instant.parse("2026-09-28T10:00:00Z")

    private fun service() =
        CheckoutService(
            catalog = PosSiteData.catalog(),
            orderIdFactory = { generatedId },
            clock = { fixedClock },
        )

    private fun request(
        items: List<CheckoutItem>,
        email: String = "ada@example.com",
        phone: String = "",
    ) = CheckoutRequest(
        items = items,
        contact = CheckoutContact(fullName = "Ada Lovelace", email = email, phone = phone),
    )

    @Test
    fun `the server prices a module selection from the canonical catalogue`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("fpa", "module", listOf("fpa-m1", "fpa-m2", "fpa-m3")))),
            )

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.total).isEqualTo(180)
        assertThat(order.items.single().unitPrice).isEqualTo(180)
    }

    @Test
    fun `a full bloc costs seven modules`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("fpa", "bloc", (1..7).map { "fpa-m$it" }))),
            )

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.total).isEqualTo(420)
    }

    @Test
    fun `the quantity multiplies the server unit price`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("cda", "module", listOf("cda-m1"), quantity = 2))),
            )

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.total).isEqualTo(120)
    }

    @Test
    fun `the authoritative order carries the paid status, the generated id and the server clock`() {
        val result = service().checkout(request(listOf(CheckoutItem("fpa", "module", listOf("fpa-m1")))))

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.id).isEqualTo(generatedId)
        assertThat(order.createdAt).isEqualTo(fixedClock)
        assertThat(order.status).isEqualTo(CheckoutService.STATUS_PAID)
        assertThat(order.contact.email).isEqualTo("ada@example.com")
        assertThat(order.contact.phone).isEmpty()
    }

    @Test
    fun `a phone only contact is accepted`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("fpa", "module", listOf("fpa-m1"))), email = "", phone = "+33612345678"),
            )

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.contact.email).isEmpty()
        assertThat(order.contact.phone).isEqualTo("+33612345678")
    }

    @Test
    fun `an empty cart is rejected`() {
        val result = service().checkout(request(emptyList()))

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.EMPTY_CART)
    }

    @Test
    fun `a contact with neither email nor phone is rejected`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("fpa", "module", listOf("fpa-m1"))), email = "  ", phone = ""),
            )

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.MISSING_CONTACT)
    }

    @Test
    fun `an unknown training is rejected instead of being silently priced`() {
        val result = service().checkout(request(listOf(CheckoutItem("ghost", "module", listOf("m1")))))

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.UNKNOWN_TRAINING)
    }

    @Test
    fun `an unknown item type is rejected`() {
        val result = service().checkout(request(listOf(CheckoutItem("fpa", "subscription", listOf("fpa-m1")))))

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.UNKNOWN_TYPE)
    }

    @Test
    fun `a module selection without modules is rejected`() {
        val result = service().checkout(request(listOf(CheckoutItem("fpa", "module", emptyList()))))

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.INVALID_SELECTION)
    }

    @Test
    fun `a selection wider than the training is rejected`() {
        val result =
            service().checkout(
                request(listOf(CheckoutItem("fpa", "module", (1..8).map { "fpa-m$it" }))),
            )

        assertThat((result as CheckoutResult.Rejected).reason).isEqualTo(CheckoutService.INVALID_SELECTION)
    }

    @Test
    fun `the priced order keeps the module selection of a bloc for the audit trail`() {
        val modules = (1..7).map { "fpa-m$it" }
        val result = service().checkout(request(listOf(CheckoutItem("fpa", "bloc", modules))))

        val order = (result as CheckoutResult.Succeeded).order
        assertThat(order.items.single().moduleIds).containsExactlyElementsOf(modules)
        assertThat(order.items.single().trainingName).isEqualTo("Formateur Professionnel d'Adultes")
    }
}
