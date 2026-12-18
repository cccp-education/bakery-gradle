package bakery.seo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CHE-ADOPT-1 — the localised SEO head audit. */
class SeoHeadLocaleAuditTest {
    private fun header(
        canonical: String,
        ogUrl: String,
        ogLocale: String,
    ) = """
        <link rel="canonical" th:href="$canonical">
        <meta property="og:url" th:content="$ogUrl">
        <meta property="og:locale" content="$ogLocale">
        """.trimIndent()

    @Test
    fun `a variant declares its own locale and prefixed URLs`() {
        val defects =
            SeoHeadLocaleAudit.audit(
                header("${'$'}{config.site_host} + 'de/' + content.uri", "${'$'}{config.site_host} + 'de/' + content.uri", "de_DE"),
                language = "de",
                defaultLanguage = "fr",
            )

        assertEquals(emptySet(), defects)
    }

    @Test
    fun `the reference stays prefixless with its own locale`() {
        val defects =
            SeoHeadLocaleAudit.audit(
                header("${'$'}{config.site_host} + content.uri", "${'$'}{config.site_host} + content.uri", "fr_FR"),
                language = "fr",
                defaultLanguage = "fr",
            )

        assertEquals(emptySet(), defects)
    }

    @Test
    fun `a variant copying the French head is rejected`() {
        val defects =
            SeoHeadLocaleAudit.audit(
                header("${'$'}{config.site_host} + content.uri", "${'$'}{config.site_host} + content.uri", "fr_FR"),
                language = "de",
                defaultLanguage = "fr",
            )

        assertTrue(SeoHeadLocaleAudit.Defect.CANONICAL_NOT_LOCALIZED in defects)
        assertTrue(SeoHeadLocaleAudit.Defect.OG_URL_NOT_LOCALIZED in defects)
        assertTrue(SeoHeadLocaleAudit.Defect.OG_LOCALE_MISMATCH in defects)
    }
}
