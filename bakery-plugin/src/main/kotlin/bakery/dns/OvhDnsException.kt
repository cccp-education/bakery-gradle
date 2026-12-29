package bakery.dns

/**
 * OVH API interaction failure (EPIC BKY-DNS).
 *
 * Carries the HTTP status and body when known. Never contains credentials.
 */
public class OvhDnsException(
    message: String,
    public val status: Int? = null,
    public val body: String? = null,
) : RuntimeException(message)
