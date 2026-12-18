package bakery.talaria.orders

/**
 * Represents an item in an order: a training module or the complete bloc.
 */
data class OrderItem(
    val trainingId: String, // "fpa" or "cda"
    val trainingName: String, // "Formateur Professionnel d'Adultes" or "Concepteur Développeur d'Applications"
    val type: String, // "module" or "bloc"
    val moduleIds: List<String>, // module IDs for type="module"; empty for "bloc"
    val moduleLabel: String, // label of the module or bloc
    val quantity: Int, // quantity of this item (>=1)
    val unitPrice: Int, // unit price in euros
) {
    init {
        require(trainingId.isNotBlank()) { "trainingId must not be blank" }
        require(trainingName.isNotBlank()) { "trainingName must not be blank" }
        require(type == "module" || type == "bloc") { "type must be either 'module' or 'bloc'" }
        if (type == "module") {
            require(moduleIds.isNotEmpty()) { "moduleIds must not be empty for module type" }
            require(moduleLabel.isNotBlank()) { "moduleLabel must not be blank for module type" }
        } else {
            // For bloc, moduleIds should be empty and moduleLabel is the label of the bloc (e.g., "Bloc complet FPA")
            require(moduleIds.isEmpty()) { "moduleIds must be empty for bloc type" }
            require(moduleLabel.isNotBlank()) { "moduleLabel must not be blank for bloc type" }
        }
        require(quantity >= 1) { "quantity must be >= 1" }
        require(unitPrice >= 0) { "unitPrice must be >= 0" }
    }

    /**
     * Returns the total price for this item (unitPrice * quantity).
     */
    fun totalPrice(): Int = unitPrice * quantity
}
