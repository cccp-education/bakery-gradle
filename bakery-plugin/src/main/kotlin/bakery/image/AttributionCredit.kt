package bakery.image

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.File

/**
 * Attribution credit read from an image-gradle `<image>.attribution.json` sidecar.
 *
 * Bakery consumes the JSON format (it never duplicates the sidecar serializer).
 * All fields are additive and optional sidecars are a no-op for generated images.
 */
public data class AttributionCredit(
    val bank: String,
    val candidateId: String,
    val title: String,
    val author: String,
    val license: String,
    val licenseUrl: String? = null,
    val sourcePageUrl: String,
    val downloadUrl: String,
    val authorProfileUrl: String? = null,
    val downloadLocationUrl: String? = null,
) {
    public fun requiresAttribution(): Boolean = AttributionLicenses.requiresAttribution(license)

    public fun line(): String {
        val authorPart = author.ifBlank { "unknown" }
        val licensePart = licenseUrl?.let { "$license ($it)" } ?: license
        return "Image: $title — $authorPart ($licensePart) — $sourcePageUrl"
    }

    public fun html(): String {
        val titleHtml = """<a href="${escape(sourcePageUrl)}" rel="noopener">${escape(title.ifBlank { sourcePageUrl })}</a>"""
        val authorHtml =
            authorProfileUrl?.let {
                """<a href="${escape(it)}" rel="noopener">${escape(author)}</a>"""
            } ?: escape(author)
        val licenseHtml =
            licenseUrl?.let {
                """<a href="${escape(it)}" rel="noopener">${escape(license)}</a>"""
            } ?: escape(license)
        return """<span class="image-credit">Image: $titleHtml — $authorHtml ($licenseHtml)</span>"""
    }

    private fun escape(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}

internal object AttributionLicenses {
    private val known: Set<String> =
        setOf("CC0", "PUBLIC_DOMAIN", "ROYALTY_FREE", "CC_BY", "CC_BY_SA", "CC_BY_NC", "CC_BY_ND", "OTHER")

    private val attributionFree: Set<String> = setOf("CC0", "PUBLIC_DOMAIN", "ROYALTY_FREE")

    fun isKnown(code: String): Boolean = code.trim().uppercase() in known

    fun requiresAttribution(code: String): Boolean = code.trim().uppercase() !in attributionFree
}

/** Reads and validates `<image>.attribution.json` sidecars next to article images. */
public object ArticleImageAttributionReader {
    private val mapper = jacksonObjectMapper()

    public fun sidecarFileFor(imageFile: File): File = File(imageFile.parentFile, "${imageFile.nameWithoutExtension}.attribution.json")

    public fun read(imageFile: File): AttributionCredit? {
        val sidecar = sidecarFileFor(imageFile)
        if (!sidecar.isFile) return null
        return runCatching { parse(sidecar.readText()) }.getOrNull()
    }

    public fun parse(text: String): AttributionCredit? {
        val root = runCatching { mapper.readTree(text) }.getOrNull() ?: return null
        if (root.isObject != true) return null
        val license =
            root
                .path("license")
                .asText("")
                .trim()
                .uppercase()
        if (!AttributionLicenses.isKnown(license)) return null
        return AttributionCredit(
            bank = root.path("bank").asText(""),
            candidateId = root.path("candidateId").asText(""),
            title = root.path("title").asText(""),
            author = root.path("author").asText(""),
            license = license,
            licenseUrl = root.path("licenseUrl").asText("").ifBlank { null },
            sourcePageUrl = root.path("sourcePageUrl").asText(""),
            downloadUrl = root.path("downloadUrl").asText(""),
            authorProfileUrl = root.path("authorProfileUrl").asText("").ifBlank { null },
            downloadLocationUrl = root.path("downloadLocationUrl").asText("").ifBlank { null },
        )
    }

    public fun validate(credit: AttributionCredit): List<String> {
        val issues = mutableListOf<String>()
        if (!AttributionLicenses.isKnown(credit.license)) issues += "unknown license"
        if (credit.bank.isBlank()) issues += "missing bank"
        if (credit.candidateId.isBlank()) issues += "missing candidateId"
        if (credit.sourcePageUrl.isBlank()) issues += "missing sourcePageUrl"
        if (credit.downloadUrl.isBlank()) issues += "missing downloadUrl"
        if (credit.requiresAttribution()) {
            if (credit.author.isBlank()) issues += "missing author"
            if (credit.licenseUrl.isNullOrBlank()) issues += "missing licenseUrl"
        }
        return issues
    }
}
