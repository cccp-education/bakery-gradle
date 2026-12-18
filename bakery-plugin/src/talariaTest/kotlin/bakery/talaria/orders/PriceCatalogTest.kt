package bakery.talaria.orders

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class PriceCatalogTest {
    @Test
    fun `the canonical shop prices are the business rule`() {
        assertThat(PriceCatalog.PRICE_PER_MODULE).isEqualTo(60)
        assertThat(PriceCatalog.MODULES_PER_FORMATION).isEqualTo(7)
        assertThat(PriceCatalog.BLOC_DISCOUNT_PCT).isEqualTo(0)
    }

    @Test
    fun `a full bloc costs seven modules`() {
        assertThat(PriceCatalog.blocPrice("fpa")).isEqualTo(420)
        assertThat(PriceCatalog.blocPrice("cda")).isEqualTo(420)
    }

    @Test
    fun `a module selection is priced per module`() {
        val item = CheckoutItem(trainingId = "fpa", type = "module", moduleIds = listOf("fpa-m1", "fpa-m2", "fpa-m3"), quantity = 1)

        assertThat(PriceCatalog.priceOf(item)).isEqualTo(180)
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

        assertThat(PriceCatalog.priceOf(item)).isEqualTo(420)
    }

    @Test
    fun `the canonical catalogue names the two sellable trainings`() {
        assertThat(PriceCatalog.trainingOf("fpa").name).isEqualTo("Formateur Professionnel d'Adultes")
        assertThat(PriceCatalog.trainingOf("cda").name).isEqualTo("Concepteur Développeur d'Applications")
        assertThat(PriceCatalog.trainings.keys).containsExactlyInAnyOrder("fpa", "cda")
    }

    @Test
    fun `an unknown training is rejected by the authoritative catalogue`() {
        assertThatThrownBy { PriceCatalog.trainingOf("ghost") }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
