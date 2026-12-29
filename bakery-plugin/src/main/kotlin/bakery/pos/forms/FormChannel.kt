package bakery.pos.forms

/**
 * Port for a submission delivery channel (email service, contact/order store, ...).
 * In Cercle 1 this is always backed by an in-memory mock; the real backend
 * (Firebase / SMTP) plugs into the same interface in EPIC T-FIREBASE.
 */
public fun interface FormChannel<T> {
    /** Attempts delivery and reports success. */
    public fun submit(submission: T): Boolean
}
