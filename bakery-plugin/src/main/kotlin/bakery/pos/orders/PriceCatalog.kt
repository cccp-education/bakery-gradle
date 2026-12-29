package bakery.pos.orders

import bakery.pos.CommerceSpec

/**
 * The server-side shop catalogue of a POS site (EPIC T-PAYMENT, US-3, decision
 * D6), loaded from the site data (`site.model.yml` `pos.commerce`).
 *
 * The client never computes the amount that gets charged: it sends *what* is
 * bought (`CheckoutItem`) and *who* buys it (`CheckoutContact`), and the Cloud
 * Function prices the order from this immutable catalogue. The values (prices,
 * trainings, modules) are site data; the rule is generic.
 */
public class PriceCatalog(
    spec: CommerceSpec,
) {
    public val pricePerModule: Int = spec.pricePerModule
    public val modulesPerFormation: Int = spec.modulesPerFormation
    public val blocDiscountPct: Int = spec.blocDiscountPct

    public data class TrainingInfo(
        val id: String,
        val name: String,
        val modules: List<String>,
    )

    /** The sellable trainings, each with its canonical module list. */
    public val trainings: Map<String, TrainingInfo> =
        spec.trainings.associate { training ->
            training.id to
                TrainingInfo(
                    id = training.id,
                    name = training.name,
                    modules = training.modules(spec.modulesPerFormation),
                )
        }

    /** The canonical training, or a rejection for an id the shop does not sell. */
    public fun trainingOf(trainingId: String): TrainingInfo =
        trainings[trainingId]
            ?: throw IllegalArgumentException("unknown training: $trainingId")

    /** The price of a complete training, bloc discount applied. */
    public fun blocPrice(trainingId: String): Int {
        trainingOf(trainingId)
        val base = modulesPerFormation * pricePerModule
        if (blocDiscountPct <= 0) return base
        return Math.round(base * (100 - blocDiscountPct) / 100.0).toInt()
    }

    /** The server price of one item: per module, or the fixed bloc price. */
    public fun priceOf(item: CheckoutItem): Int =
        when (item.type) {
            "module" -> item.moduleIds.size * pricePerModule
            "bloc" -> blocPrice(item.trainingId)
            else -> throw IllegalArgumentException("unknown type: ${item.type}")
        }

    /** Whether the selection is a valid subset of the training's modules. */
    public fun isValidSelection(item: CheckoutItem): Boolean {
        val training = trainingOf(item.trainingId)
        if (item.moduleIds.isEmpty()) return false
        if (item.moduleIds.size > training.modules.size) return false
        return item.moduleIds.all { it in training.modules }
    }
}
