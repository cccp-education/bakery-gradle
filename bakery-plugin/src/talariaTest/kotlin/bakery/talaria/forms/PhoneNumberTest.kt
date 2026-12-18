package bakery.talaria.forms

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PhoneNumberTest {
    @Test
    fun `normalize strips formatting separators from a national number`() {
        assertThat(PhoneNumber.normalize("06 12 34 56 78")).isEqualTo("0612345678")
        assertThat(PhoneNumber.normalize("06.12.34.56.78")).isEqualTo("0612345678")
        assertThat(PhoneNumber.normalize("06-12-34-56-78")).isEqualTo("0612345678")
        assertThat(PhoneNumber.normalize("(06) 12 34 56 78")).isEqualTo("0612345678")
    }

    @Test
    fun `normalize keeps the international plus prefix`() {
        assertThat(PhoneNumber.normalize("+33 6 12 34 56 78")).isEqualTo("+33612345678")
        assertThat(PhoneNumber.normalize("+33 (0)6 12 34 56 78")).isEqualTo("+330612345678")
    }

    @Test
    fun `normalize trims surrounding whitespace`() {
        assertThat(PhoneNumber.normalize("  +33612345678  ")).isEqualTo("+33612345678")
    }

    @Test
    fun `normalize drops a plus sign that is not leading`() {
        assertThat(PhoneNumber.normalize("06 12+34")).isEqualTo("061234")
    }

    @Test
    fun `normalize is idempotent on an E164 number`() {
        assertThat(PhoneNumber.normalize("+33612345678")).isEqualTo("+33612345678")
    }

    @Test
    fun `normalize maps blank input to an empty string`() {
        assertThat(PhoneNumber.normalize("")).isEqualTo("")
        assertThat(PhoneNumber.normalize("   ")).isEqualTo("")
    }

    @Test
    fun `isValid accepts national numbers of 10 to 15 digits`() {
        assertThat(PhoneNumber.isValid("0612345678")).isTrue
        assertThat(PhoneNumber.isValid("123456789012345")).isTrue
        assertThat(PhoneNumber.isValid("06 12 34 56 78")).isTrue
    }

    @Test
    fun `isValid accepts E164 numbers`() {
        assertThat(PhoneNumber.isValid("+33612345678")).isTrue
        assertThat(PhoneNumber.isValid("+33 6 12 34 56 78")).isTrue
        assertThat(PhoneNumber.isValid("+14155552671")).isTrue
    }

    @Test
    fun `isValid rejects national numbers outside 10 to 15 digits`() {
        assertThat(PhoneNumber.isValid("123456789")).isFalse
        assertThat(PhoneNumber.isValid("1234567890123456")).isFalse
    }

    @Test
    fun `isValid rejects malformed E164 numbers`() {
        assertThat(PhoneNumber.isValid("+033612345678")).isFalse
        assertThat(PhoneNumber.isValid("+123456")).isFalse
        assertThat(PhoneNumber.isValid("+1234567890123456")).isFalse
    }

    @Test
    fun `isValid rejects letters and blank input`() {
        assertThat(PhoneNumber.isValid("abcdef")).isFalse
        assertThat(PhoneNumber.isValid("+33ABC")).isFalse
        assertThat(PhoneNumber.isValid("")).isFalse
        assertThat(PhoneNumber.isValid("   ")).isFalse
    }
}
