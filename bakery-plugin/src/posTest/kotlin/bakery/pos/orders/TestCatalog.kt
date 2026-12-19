package bakery.pos.orders

import bakery.pos.CommerceSpec
import bakery.pos.TrainingSpec

/**
 * GBL-025 — the POS business proofs own their catalogue fixture so they no
 * longer read a private site tree. The rules under test (pricing, selection,
 * rejection) are generic; these values mirror the canonical shop contract the
 * assertions describe.
 */
object TestCatalog {
    private val spec =
        CommerceSpec(
            pricePerModule = 60,
            modulesPerFormation = 7,
            blocDiscountPct = 0,
            trainings =
                listOf(
                    TrainingSpec(id = "fpa", name = "Formateur Professionnel d'Adultes", modulePrefix = "fpa"),
                    TrainingSpec(id = "cda", name = "Concepteur Développeur d'Applications", modulePrefix = "cda"),
                ),
        )

    fun catalog(): PriceCatalog = PriceCatalog(spec)
}
