package bakery.site.structure

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class SiteStructureModeTest {
    @Test
    fun `the wire values are the stable kebab-case slugs`() {
        assertThat(SiteStructureMode.entries.map { it.wire })
            .containsExactly("basic", "blog", "personal-brand", "pos", "software-lib")
    }

    @Test
    fun `the parser is case and space insensitive`() {
        assertThat(SiteStructureMode.from(" PERSONAL-BRAND ")).isEqualTo(SiteStructureMode.PERSONAL_BRAND)
        assertThat(SiteStructureMode.from("software-lib")).isEqualTo(SiteStructureMode.SOFTWARE_LIB)
    }

    @Test
    fun `an unknown mode is rejected with the expected values`() {
        assertThatThrownBy { SiteStructureMode.from("showcase") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("Unknown site structure mode 'showcase'")
            .hasMessageContaining("personal-brand")
    }
}
