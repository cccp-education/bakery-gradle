package bakery.pos.deploy

import bakery.pos.PosSpec
import bakery.pos.loadPosSpec
import java.io.File

public data class MissingPhoneInputAsset(
    val asset: String,
)

public data class PhoneInputReport(
    val missing: List<MissingPhoneInputAsset>,
) {
    val isSuccess: Boolean get() = missing.isEmpty()
}

/**
 * Guards the international dial-code selector on the site phone field.
 *
 * The reference site gives its phone input a country flag + dial-code dropdown
 * through the `intl-tel-input` library. This site must mirror that plumbing: the stylesheet in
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
public class PhoneInputGuard(
    private val spec: PosSpec = loadPosSpec(File(System.getProperty("site.projectDir", "."))),
) {
    private val phone = spec.phone
    private val version = phone.version
    private val headerStylesheet = phone.headerStylesheet.replace(VERSION_TOKEN, version)
    private val footerLibrary = phone.footerLibrary.replace(VERSION_TOKEN, version)

    public fun expectedVersion(): String = version

    public fun verify(jbakeDir: File): PhoneInputReport {
        if (!jbakeDir.exists() || !jbakeDir.isDirectory) {
            return PhoneInputReport(listOf(MissingPhoneInputAsset(MISSING_JBAKE_DIRECTORY)))
        }

        val header = jbakeDir.resolve("templates/header.thyme")
        val footer = jbakeDir.resolve("templates/footer.thyme")
        val module = jbakeDir.resolve("assets/js/phone-input.js")
        val format = jbakeDir.resolve("assets/js/phone-format.js")

        val missing =
            buildList {
                if (!header.contains(headerStylesheet)) {
                    add(MissingPhoneInputAsset(HEADER_STYLESHEET))
                }
                if (!footer.contains(footerLibrary)) {
                    add(MissingPhoneInputAsset(FOOTER_LIBRARY))
                }
                if (!footer.contains(phone.footerModule)) {
                    add(MissingPhoneInputAsset(FOOTER_MODULE))
                }
                if (!footer.contains(phone.footerFormatModule)) {
                    add(MissingPhoneInputAsset(FOOTER_FORMAT_MODULE))
                }
                if (!module.contains(phone.moduleInit)) {
                    add(MissingPhoneInputAsset(MODULE_INIT))
                }
                if (!format.contains(phone.formatMarker)) {
                    add(MissingPhoneInputAsset(FORMAT_MODULE))
                }
            }
        return PhoneInputReport(missing)
    }

    private fun File.contains(fragment: String): Boolean = exists() && isFile && readText().contains(fragment)

    public companion object {
        public const val VERSION_TOKEN: String = "{version}"
        public const val CONVENTION_VERSION: String = "25.10.1"
        public const val HEADER_STYLESHEET: String = "templates/header.thyme → intlTelInput.css"
        public const val FOOTER_LIBRARY: String = "templates/footer.thyme → intlTelInput.min.js"
        public const val FOOTER_MODULE: String = "templates/footer.thyme → phone-input.js"
        public const val FOOTER_FORMAT_MODULE: String = "templates/footer.thyme → phone-format.js"
        public const val MODULE_INIT: String = "assets/js/phone-input.js → intlTelInput(init)"
        public const val FORMAT_MODULE: String = "assets/js/phone-format.js → E.164 normalisation"
        public const val MISSING_JBAKE_DIRECTORY: String = "<jbake-directory-missing>"
    }
}
