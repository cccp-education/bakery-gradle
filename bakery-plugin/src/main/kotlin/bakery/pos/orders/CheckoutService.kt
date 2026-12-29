package bakery.pos.orders

import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ThreadLocalRandom

/**
 * The checkout result — a sealed verdict, never an exception across the
 * function boundary (EPIC T-PAYMENT, US-3).
 */
public sealed interface CheckoutResult {
    public data class Succeeded(
        val order: CheckoutOrder,
    ) : CheckoutResult

    public data class Rejected(
        val reason: String,
    ) : CheckoutResult
}

/**
 * The authoritative checkout service (EPIC T-PAYMENT, US-3, decision D6).
 *
 * This is the domain the Cloud Function `checkout` runs: it **recomputes the
 * total server-side** from [PriceCatalog] instead of trusting the client, mints
 * the `TC-` order id, stamps the server clock and returns the order the caller
 * is allowed to see. The client total (`firebase-payment-gateway.js` strips it
 * anyway) is never read.
 *
 * The id factory and the clock are injected so the domain stays deterministic
 * in Cercle 1 — the Cloud Function supplies the real ones.
 */
public class CheckoutService(
    private val catalog: PriceCatalog,
    private val orderIdFactory: (Instant) -> String = ::defaultOrderId,
    private val clock: () -> Instant = Instant::now,
) {
    public fun checkout(request: CheckoutRequest): CheckoutResult {
        val contact = request.contact
        val email = contact.email.trim()
        val phone = contact.phone.trim()
        if (email.isEmpty() && phone.isEmpty()) {
            return CheckoutResult.Rejected(MISSING_CONTACT)
        }

        if (request.items.isEmpty()) {
            return CheckoutResult.Rejected(EMPTY_CART)
        }

        val items = mutableListOf<CheckoutOrderItem>()
        for (item in request.items) {
            val training =
                catalog.trainings[item.trainingId]
                    ?: return CheckoutResult.Rejected(UNKNOWN_TRAINING)
            if (item.type != "module" && item.type != "bloc") {
                return CheckoutResult.Rejected(UNKNOWN_TYPE)
            }
            if (!catalog.isValidSelection(item)) {
                return CheckoutResult.Rejected(INVALID_SELECTION)
            }
            items +=
                CheckoutOrderItem(
                    trainingId = training.id,
                    trainingName = training.name,
                    type = item.type,
                    moduleIds = item.moduleIds,
                    moduleLabel = moduleLabel(training, item),
                    quantity = item.quantity.coerceAtLeast(1),
                    unitPrice = catalog.priceOf(item),
                )
        }

        val now = clock()
        val order =
            CheckoutOrder(
                id = orderIdFactory(now),
                createdAt = now,
                items = items,
                total = items.sumOf { it.totalPrice() },
                contact =
                    CheckoutContact(
                        fullName = contact.fullName.trim(),
                        email = email,
                        phone = phone,
                    ),
                status = STATUS_PAID,
            )
        return CheckoutResult.Succeeded(order)
    }

    private fun moduleLabel(
        training: PriceCatalog.TrainingInfo,
        item: CheckoutItem,
    ): String =
        if (item.type == "bloc") {
            "Bloc complet ${training.id.uppercase()}"
        } else {
            "${item.moduleIds.size} modules ${training.id.uppercase()}"
        }

    public companion object {
        public const val STATUS_PAID: String = "PAYE"

        public const val EMPTY_CART: String = "empty cart"
        public const val MISSING_CONTACT: String = "missing contact (email or phone)"
        public const val UNKNOWN_TRAINING: String = "unknown training"
        public const val UNKNOWN_TYPE: String = "unknown type"
        public const val INVALID_SELECTION: String = "invalid selection"
    }
}

/** Mints the authoritative `TC-YYYYMMDD-NNNN` order id from the server clock. */
internal fun defaultOrderId(now: Instant): String {
    val date = now.atZone(ZoneOffset.UTC)
    val ymd = "%04d%02d%02d".format(date.year, date.monthValue, date.dayOfMonth)
    val suffix = 1000 + ThreadLocalRandom.current().nextInt(9000)
    return "TC-$ymd-$suffix"
}
