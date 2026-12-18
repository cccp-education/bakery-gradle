package bakery.talaria.orders

/**
 * The canonical, server-side shop catalogue (EPIC T-PAYMENT, US-3, decision D6).
 *
 * The client never computes the amount that gets charged: it sends *what* is
 * bought (`CheckoutItem`) and *who* buys it (`CheckoutContact`), and the Cloud
 * Function prices the order from this immutable catalogue. A tampered client
 * price is therefore irrelevant — the server total primes (D6).
 *
 * Prices are the business rule of `AGENT.adoc`: 60 € per module, a complete
 * training is 7 modules, and an optional bloc discount (0 % today).
 */
object PriceCatalog {
    const val PRICE_PER_MODULE = 60
    const val MODULES_PER_FORMATION = 7
    const val BLOC_DISCOUNT_PCT = 0

    data class TrainingInfo(
        val id: String,
        val name: String,
        val modules: List<String>,
    )

    /** The two sellable trainings, each with its canonical module list. */
    val trainings: Map<String, TrainingInfo> =
        listOf(
            TrainingInfo(
                id = "fpa",
                name = "Formateur Professionnel d'Adultes",
                modules = (1..MODULES_PER_FORMATION).map { "fpa-m$it" },
            ),
            TrainingInfo(
                id = "cda",
                name = "Concepteur Développeur d'Applications",
                modules = (1..MODULES_PER_FORMATION).map { "cda-m$it" },
            ),
        ).associateBy { it.id }

    /** The canonical training, or a rejection for an id the shop does not sell. */
    fun trainingOf(trainingId: String): TrainingInfo =
        trainings[trainingId]
            ?: throw IllegalArgumentException("unknown training: $trainingId")

    /** The price of a complete training, bloc discount applied. */
    fun blocPrice(trainingId: String): Int {
        trainingOf(trainingId)
        val base = MODULES_PER_FORMATION * PRICE_PER_MODULE
        if (BLOC_DISCOUNT_PCT <= 0) return base
        return Math.round(base * (100 - BLOC_DISCOUNT_PCT) / 100.0).toInt()
    }

    /** The server price of one item: per module, or the fixed bloc price. */
    fun priceOf(item: CheckoutItem): Int =
        when (item.type) {
            "module" -> item.moduleIds.size * PRICE_PER_MODULE
            "bloc" -> blocPrice(item.trainingId)
            else -> throw IllegalArgumentException("unknown type: ${item.type}")
        }

    /** Whether the selection is a valid subset of the training's modules. */
    fun isValidSelection(item: CheckoutItem): Boolean {
        val training = trainingOf(item.trainingId)
        if (item.moduleIds.isEmpty()) return false
        if (item.moduleIds.size > training.modules.size) return false
        return item.moduleIds.all { it in training.modules }
    }
}
