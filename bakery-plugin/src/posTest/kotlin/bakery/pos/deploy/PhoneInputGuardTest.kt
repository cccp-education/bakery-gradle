package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class PhoneInputGuardTest {
    @Test
    fun `guard declares the pinned intl-tel-input version`() {
        val guard = PhoneInputGuard()

        assertThat(guard.expectedVersion()).isEqualTo("25.10.1")
    }

    @Test
    fun `verify passes when the dial-code selector is fully wired`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isTrue
        assertThat(result.missing).isEmpty()
    }

    @Test
    fun `verify reports the missing header stylesheet`() {
        val jbake =
            fixtures(
                header = "<head></head>",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).containsExactly(
            MissingPhoneInputAsset(PhoneInputGuard.HEADER_STYLESHEET),
        )
    }

    @Test
    fun `verify reports the missing footer script`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer = "<div id=\"site-footer\"></div>",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing)
            .contains(MissingPhoneInputAsset(PhoneInputGuard.FOOTER_LIBRARY))
            .contains(MissingPhoneInputAsset(PhoneInputGuard.FOOTER_MODULE))
    }

    @Test
    fun `verify reports the pinned version drift in the footer library`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@24.0.0/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).containsExactly(
            MissingPhoneInputAsset(PhoneInputGuard.FOOTER_LIBRARY),
        )
    }

    @Test
    fun `verify reports the missing initialisation in the module`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = "var nothing = true;",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).containsExactly(
            MissingPhoneInputAsset(PhoneInputGuard.MODULE_INIT),
        )
    }

    @Test
    fun `verify reports the missing normalisation module wiring`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(MissingPhoneInputAsset(PhoneInputGuard.FOOTER_FORMAT_MODULE))
    }

    @Test
    fun `verify reports the missing normalisation module file`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
            )
        java.io.File(jbake, "assets/js/phone-format.js").delete()

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(MissingPhoneInputAsset(PhoneInputGuard.FORMAT_MODULE))
    }

    @Test
    fun `verify reports a normalisation module without the E164 rule`() {
        val jbake =
            fixtures(
                header = """<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/css/intlTelInput.css">""",
                footer =
                    """<script src="https://cdn.jsdelivr.net/npm/intl-tel-input@25.10.1/build/js/intlTelInput.min.js"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-format.js'"></script>""" +
                        """<script th:src="'js/phone-input.js'"></script>""",
                module = """intlTelInput(element, { initialCountry: "fr" });""",
                format = "function normalize(raw) { return raw; }",
            )

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess).isFalse
        assertThat(result.missing).contains(MissingPhoneInputAsset(PhoneInputGuard.FORMAT_MODULE))
    }

    @Test
    @Tag("site")
    fun `verify passes on the real talaria phone plumbing`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile
        val jbake = projectDir.resolve("jbake")

        val result = PhoneInputGuard().verify(jbake)

        assertThat(result.isSuccess)
            .withFailMessage("Phone input plumbing incomplete: ${result.missing}")
            .isTrue
    }

    private fun fixtures(
        header: String,
        footer: String,
        module: String,
        format: String? = DEFAULT_FORMAT,
    ): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-phone-test-${System.nanoTime()}")
        dir.resolve("templates").mkdirs()
        dir.resolve("assets/js").mkdirs()
        File(dir, "templates/header.thyme").writeText(header)
        File(dir, "templates/footer.thyme").writeText(footer)
        File(dir, "assets/js/phone-input.js").writeText(module)
        if (format != null) {
            File(dir, "assets/js/phone-format.js").writeText(format)
        }
        return dir
    }

    companion object {
        private const val DEFAULT_FORMAT =
            "var E164_PATTERN = /^\\+[1-9]\\d{6,14}$/;\nfunction normalize(raw) { return raw; }"
    }
}
