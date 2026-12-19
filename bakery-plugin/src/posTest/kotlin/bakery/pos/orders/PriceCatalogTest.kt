package bakery.pos.orders

import bakery.pos.deploy.PosSiteData
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class PriceCatalogTest {
    private fun catalog() = PosSiteData.catalog()

    @Test
    fun `the canonical shop prices are the site data`() {
        assertThat(catalog().pricePerModule).isEqualTo(60)
        assertThat(catalog().modulesPerFormation).isEqualTo(7)
        assertThat(catalog().blocDiscountPct).isEqualTo(0)
    }

    @Test
    fun `a full bloc costs seven modules`() {
        assertThat(catalog().blocPrice("fpa")).isEqualTo(420)
        assertThat(catalog().blocPrice("cda")).isEqualTo(420)
    }

    @Test
    fun `a module selection is priced per module`() {
        val item = CheckoutItem(trainingId = "fpa", type = "module", moduleIds = listOf("fpa-m1", "fpa-m2", "fpa-m3"), quantity = 1)

        assertThat(catalog().priceOf(item)).isEqualTo(180)
    }

    @Test
    fun `a bloc selection is priced by the fixed bloc price, whatever the module list`() {
        val item =
            CheckoutItem(
                trainingId = "fpa",
                type = "bloc",
                moduleIds = (1..7).map { "fpa-m$it" },
                quantity = 1,
            )

        assertThat(catalog().priceOf(item)).isEqualTo(420)
    }

    @Test
    fun `the canonical catalogue names the two sellable trainings`() {
        assertThat(catalog().trainingOf("fpa").name).isEqualTo("Formateur Professionnel d'Adultes")
        assertThat(catalog().trainingOf("cda").name).isEqualTo("Concepteur Développeur d'Applications")
        assertThat(catalog().trainings.keys).containsExactlyInAnyOrder("fpa", "cda")
    }

    @Test
    fun `an unknown training is rejected by the authoritative catalogue`() {
        assertThatThrownBy { catalog().trainingOf("ghost") }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
