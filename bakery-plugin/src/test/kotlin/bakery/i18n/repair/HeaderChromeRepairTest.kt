package bakery.i18n.repair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — the deterministic repair of the variant head
 * chrome.
 *
 * The native title already sits in the `<title>` body (translated by
 * `translateTemplates`), so it is the source of truth for the Thymeleaf fallback
 * and the JSON-LD brand. The description, breadcrumb and hero alt come from the
 * caller (frozen interface catalogs). The repair is idempotent.
 */
class HeaderChromeRepairTest {
    private val markers =
        HeaderChromeMarkers(
            brand = "Cheroliv",
            frenchBrand = "Cheroliv - Développeur Formateur | Ingénierie Pédagogique",
            frenchJobTitle = "Développeur Formateur | Ingénierie Pédagogique",
            frenchDescription =
                "Développeur formateur spécialisé en ingénierie pédagogique. " +
                    "Conception et développement de solutions e-learning innovantes.",
            frenchHomeLabel = "Accueil",
            frenchLanguageCode = "fr",
            frenchHints = listOf("Ingénierie", "Pédagogique"),
        )

    private val repair = HeaderChromeRepair(markers)

    private val description = "ڈویلپر ٹرینر | تعلیمی انجینئرنگ"
    private val home = "ہوم"
    private val heroCard = "تعلیمی جدت"

    @Test
    fun `the Thymeleaf fallback and the JSON-LD brand become the localized title`() {
        val template =
            """
            <title th:text="${'$'}{!#strings.isEmpty(content.title)} ? ${'$'}{content.title} + ' — Cheroliv' : 'Cheroliv - Développeur Formateur | Ingénierie Pédagogique'">Cheroliv - ڈویلپر ٹرینر | تعلیمی انجینئرنگ</title>
            <meta property="og:title" th:content="'Cheroliv - Développeur Formateur | Ingénierie Pédagogique'"/>
            <meta name="twitter:title" th:content="'Cheroliv - Développeur Formateur | Ingénierie Pédagogique'"/>
            "name": "Cheroliv - Développeur Formateur | Ingénierie Pédagogique",
            "jobTitle": "Développeur Formateur | Ingénierie Pédagogique",
            """.trimIndent()

        val result = repair.repair(template, "ur", description, home, heroCard)

        assertFalse(result.output.contains("Développeur Formateur"))
        assertTrue(result.output.contains("'Cheroliv - ڈویلپر ٹرینر | تعلیمی انجینئرنگ'"))
        assertTrue(result.output.contains("\"name\": \"Cheroliv - ڈویلپر ٹرینر | تعلیمی انجینئرنگ\""))
        assertTrue(result.output.contains("\"jobTitle\": \"ڈویلپر ٹرینر | تعلیمی انجینئرنگ\""))
        assertTrue(result.changedSlots.containsAll(listOf("brand", "jobTitle")))
    }

    @Test
    fun `the reference default description and inLanguage are localised`() {
        val template =
            """
            pageDesc=${'$'}{#strings.defaultString(content.summary, 'Développeur formateur spécialisé en ingénierie pédagogique. Conception et développement de solutions e-learning innovantes.')}
            "inLanguage": "fr",
            """.trimIndent()

        val result = repair.repair(template, "ur", description, home, heroCard)

        assertTrue(result.output.contains(description))
        assertTrue(result.output.contains("\"inLanguage\": \"ur\""))
        assertFalse(result.output.contains("Développeur formateur"))
        assertFalse(result.output.contains("\"fr\""))
    }

    @Test
    fun `a reference parenthetical in the localized title is removed`() {
        val template =
            """
            <title>Cheroliv - ডেভেলপার প্রশিক্ষক | শিক্ষাগত প্রকৌশল (Ingénierie Pédagogique)</title>
            "name": "Cheroliv - Développeur Formateur | Ingénierie Pédagogique",
            """.trimIndent()

        val result = repair.repair(template, "bn", "ডেভেলপার প্রশিক্ষক", "হোম", "শিক্ষণ নবীকরণ")

        assertFalse(result.output.contains("Ingénierie Pédagogique"))
        assertTrue(result.output.contains("শিক্ষাগত প্রকৌশল</title>"))
        assertTrue(result.changedSlots.contains("title"))
    }

    @Test
    fun `the article breadcrumb uses the native home label`() {
        val template = """{ "@type": "ListItem", "position": 1, "name": "Accueil", "item": '' },"""

        val result = repair.repair(template, "ur", description, home, heroCard)

        assertTrue(result.output.contains("\"name\": \"$home\""))
        assertTrue(result.changedSlots.contains("breadcrumb"))
    }

    @Test
    fun `the hero alt parenthetical is replaced by the native card title`() {
        val template = """<img src="img/x.svg" class="hero-svg-icon" alt="تعلیمی جدت (Innovation Pédagogique)"/>"""

        val result = repair.repair(template, "ur", description, home, heroCard)

        assertEquals("""<img src="img/x.svg" class="hero-svg-icon" alt="$heroCard"/>""", result.output)
        assertTrue(result.changedSlots.contains("heroAlt"))
    }

    @Test
    fun `a reference parenthetical in a localized heading is removed`() {
        val template =
            """<h3 class="mb-4">শিক্ষা প্রকৌশলে দক্ষতা (Expertise en Ingénierie Pédagogique)</h3>"""

        val result = repair.repair(template, "bn", "ডেভেলপার প্রশিক্ষক", "হোম", "শিক্ষণ নবীকরণ")

        assertEquals("""<h3 class="mb-4">শিক্ষা প্রকৌশলে দক্ষতা</h3>""", result.output)
        assertTrue(result.changedSlots.contains("frenchParenthetical"))
    }

    @Test
    fun `a repaired template is a byte-identical no-op on the second pass`() {
        val template =
            """
            <title>Cheroliv - ڈویلپر ٹرینر | تعلیمی انجینئرنگ</title>
            "name": "Cheroliv - Développeur Formateur | Ingénierie Pédagogique",
            "jobTitle": "Développeur Formateur | Ingénierie Pédagogique",
            "inLanguage": "fr",
            "name": "Accueil",
            """.trimIndent()

        val once = repair.repair(template, "ur", description, home, heroCard).output
        val twice = repair.repair(once, "ur", description, home, heroCard)

        assertEquals(once, twice.output)
        assertTrue(twice.changedSlots.isEmpty())
    }
}
