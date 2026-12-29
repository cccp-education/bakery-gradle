package bakery.pos.forms

/**
 * Pure phone-number normalisation shared by every POS form.
 *
 * The `intl-tel-input` dial-code selector (see `phone-input.js`) formats the value
 * it controls using the selected country's grouping — e.g. `06 12 34 56 78`. A raw
 * digit-only check would reject every number typed through the selector. This value
 * object keeps a single normalisation rule so the browser and the server agree on
 * what a valid phone number is.
 *
 * National numbers keep their leading zero (`06 12 34 56 78` → `0612345678`);
 * international numbers keep the leading `+` in E.164 form (`+33 6 12 34 56 78`
 * → `+33612345678`). Formatting separators (spaces, dots, dashes, parentheses) are
 * stripped; a `+` anywhere but the first position is dropped.
 */
public object PhoneNumber {
    private val SEPARATORS = Regex("[\\s.()\\-]")
    private val NATIONAL_PATTERN = Regex("^\\d{10,15}$")
    private val E164_PATTERN = Regex("^\\+[1-9]\\d{6,14}$")

    /**
     * Reduces a human-formatted phone string to its comparable digits-only form,
     * preserving a leading `+`. Blank input collapses to an empty string.
     */
    public fun normalize(raw: String): String {
        val withoutSeparators = raw.trim().replace(SEPARATORS, "")
        val hasLeadingPlus = withoutSeparators.startsWith("+")
        val digits = withoutSeparators.replace("+", "")
        return if (hasLeadingPlus) "+$digits" else digits
    }

    /** Tells whether [raw] is a valid national (10-15 digits) or E.164 number. */
    public fun isValid(raw: String): Boolean {
        val normalized = normalize(raw)
        return NATIONAL_PATTERN.matches(normalized) || E164_PATTERN.matches(normalized)
    }
}
