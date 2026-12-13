package bakery.langswitch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * CHE-BAKERY-EXTRACT US-5 — the switcher entry is a value object with explicit
 * invariants: a real two-letter lowercase code, a native label, a flag glyph and
 * a native aria-label. A malformed entry fails at construction, never at render.
 */
class LangSwitchOptionTest {
    @Test
    fun `accepts a well-formed entry`() {
        val option = LangSwitchOption("fr", "Français", "🇫🇷", "Sélectionner la langue")

        assertThat(option.code).isEqualTo("fr")
        assertThat(option.nativeName).isEqualTo("Français")
        assertThat(option.flag).isEqualTo("🇫🇷")
        assertThat(option.switcherLabel).isEqualTo("Sélectionner la langue")
    }

    @Test
    fun `defaults the switcher label to English when omitted`() {
        assertThat(LangSwitchOption("en", "English", "🇬🇧").switcherLabel)
            .isEqualTo("Select language")
    }

    @Test
    fun `rejects an uppercase code`() {
        assertThrows<IllegalArgumentException> {
            LangSwitchOption("FR", "Français", "🇫🇷")
        }
    }

    @Test
    fun `rejects a three-letter code`() {
        assertThrows<IllegalArgumentException> {
            LangSwitchOption("fra", "Français", "🇫🇷")
        }
    }

    @Test
    fun `rejects a blank native name`() {
        assertThrows<IllegalArgumentException> {
            LangSwitchOption("fr", " ", "🇫🇷")
        }
    }

    @Test
    fun `rejects a blank flag`() {
        assertThrows<IllegalArgumentException> {
            LangSwitchOption("fr", "Français", " ")
        }
    }

    @Test
    fun `rejects a blank switcher label`() {
        assertThrows<IllegalArgumentException> {
            LangSwitchOption("fr", "Français", "🇫🇷", switcherLabel = " ")
        }
    }
}
