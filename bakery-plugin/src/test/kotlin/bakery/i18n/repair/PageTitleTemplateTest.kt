package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** CHE-VARIANT-PAGE-GUARD — the page template `<h1>` is the title source of truth. */
class PageTitleTemplateTest {

    @Test
    fun `extracts the localized h1 text`() {
        val html = "<header><h1 class=\"display-5 fw-bold\">مدونة</h1></header>"

        assertEquals("مدونة", PageTitleTemplate.extract(html))
    }

    @Test
    fun `strips nested markup and collapses whitespace`() {
        val html = "<h1><span>Le</span>   Blog <em>tech</em></h1>"

        assertEquals("Le Blog tech", PageTitleTemplate.extract(html))
    }

    @Test
    fun `returns null without an h1`() {
        assertNull(PageTitleTemplate.extract("<main><p>No title</p></main>"))
    }

    @Test
    fun `returns null for a blank h1`() {
        assertNull(PageTitleTemplate.extract("<h1>   </h1>"))
    }
}
