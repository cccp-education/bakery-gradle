package bakery.site.appearance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * CHE-SITE-DATA-ONLY SS-7-4 — the semantic contact-form legend: structure-anchored,
 * comment-aware and idempotent.
 */
class ContactFormLegendTest {
    @Test
    fun `wraps a live contact form in a fieldset with a legend`() {
        val template =
            """
            <section>
              <form id="contact-form" action="/x" method="post">
                <input name="name">
              </form>
              <div id="alert"></div>
            </section>
            """.trimIndent()

        val result = ContactFormLegend.apply(template, "Contact")

        assertThat(result.inserted).isTrue()
        assertThat(result.output).contains("<fieldset>")
        assertThat(result.output).contains("""<legend class="contact-form-legend">Contact</legend>""")
        assertThat(result.output).contains("</fieldset>")
        // The alert div lives outside the form: it stays outside the fieldset.
        assertThat(result.output).contains("<div id=\"alert\"></div>")
    }

    @Test
    fun `a converged form is a byte-identical no-op`() {
        val template =
            """
            <form id="contact-form">
              <fieldset>
                <legend class="contact-form-legend">Contact</legend>
              </fieldset>
            </form>
            """.trimIndent()

        val result = ContactFormLegend.apply(template, "Contact")

        assertThat(result.inserted).isFalse()
        assertThat(result.output).isEqualTo(template)
    }

    @Test
    fun `a commented-out form is never targeted`() {
        val template =
            """
            <!--
            <form id="contact-form">
              <input name="x">
            </form>
            -->
            """.trimIndent()

        val result = ContactFormLegend.apply(template, "Contact")

        assertThat(result.inserted).isFalse()
        assertThat(result.output).isEqualTo(template)
    }

    @Test
    fun `a template without a contact form is left unchanged`() {
        val template = "<section><p>No form</p></section>"

        val result = ContactFormLegend.apply(template, "Contact")

        assertThat(result.inserted).isFalse()
        assertThat(result.output).isEqualTo(template)
    }

    @Test
    fun `a blank title is rejected`() {
        assertThat(
            runCatching { ContactFormLegend.apply("<form id=\"contact-form\"></form>", " ") }.isFailure,
        ).isTrue()
    }
}
