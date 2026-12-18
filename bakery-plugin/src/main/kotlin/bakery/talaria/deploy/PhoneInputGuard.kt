package bakery.talaria.deploy

import java.io.File

data class MissingPhoneInputAsset(
    val asset: String,
)

data class PhoneInputReport(
    val missing: List<MissingPhoneInputAsset>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the international dial-code selector on the talaria phone field.
 *
 * `cheroliv.com` gives its phone input a country flag + dial-code dropdown through
 * the `intl-tel-input` library. talaria must mirror that plumbing: the stylesheet in
 * `header.thyme`, the library and the wiring module in `footer.thyme`, and the
 * `intlTelInput(...)` initialisation in `phone-input.js`. A silent drift (dropped
 * asset, stale version, removed init) degrades the field back to a bare input — this
 * guard fails the build instead.
 *
 * The selector formats the value it controls with the country grouping
 * (`06 12 34 56 78`), so a raw digit-only check would reject it. The shared
 * `phone-format.js` normalisation module (and its E.164 rule) is part of the
 * contract: without it the form silently rejects every dial-code-formatted number.
 */
class PhoneInputGuard(
    private val version: String = CONVENTION_VERSION,
) {
    fun expectedVersion(): String = version

    fun verify(jbakeDir: File): PhoneInputReport {
        if (!jbakeDir.exists() || !jbakeDir.isDirectory) {
            return PhoneInputReport(listOf(MissingPhoneInputAsset(MISSING_JBAKE_DIRECTORY)))
        }

        val header = jbakeDir.resolve("templates/header.thyme")
        val footer = jbakeDir.resolve("templates/footer.thyme")
        val module = jbakeDir.resolve("assets/js/phone-input.js")
        val format = jbakeDir.resolve("assets/js/phone-format.js")

        val missing =
            buildList {
                if (!header.contains("intl-tel-input@$version/build/css/intlTelInput.css")) {
                    add(MissingPhoneInputAsset(HEADER_STYLESHEET))
                }
                if (!footer.contains("intl-tel-input@$version/build/js/intlTelInput.min.js")) {
                    add(MissingPhoneInputAsset(FOOTER_LIBRARY))
                }
                if (!footer.contains("phone-input.js")) {
                    add(MissingPhoneInputAsset(FOOTER_MODULE))
                }
                if (!footer.contains("phone-format.js")) {
                    add(MissingPhoneInputAsset(FOOTER_FORMAT_MODULE))
                }
                if (!module.contains("initialCountry")) {
                    add(MissingPhoneInputAsset(MODULE_INIT))
                }
                if (!format.contains("E164")) {
                    add(MissingPhoneInputAsset(FORMAT_MODULE))
                }
            }
        return PhoneInputReport(missing)
    }

    private fun File.contains(fragment: String): Boolean = exists() && isFile && readText().contains(fragment)

    companion object {
        const val CONVENTION_VERSION = "25.10.1"
        const val HEADER_STYLESHEET = "templates/header.thyme → intlTelInput.css"
        const val FOOTER_LIBRARY = "templates/footer.thyme → intlTelInput.min.js"
        const val FOOTER_MODULE = "templates/footer.thyme → phone-input.js"
        const val FOOTER_FORMAT_MODULE = "templates/footer.thyme → phone-format.js"
        const val MODULE_INIT = "assets/js/phone-input.js → intlTelInput(init)"
        const val FORMAT_MODULE = "assets/js/phone-format.js → E.164 normalisation"
        const val MISSING_JBAKE_DIRECTORY = "<jbake-directory-missing>"
    }
}
