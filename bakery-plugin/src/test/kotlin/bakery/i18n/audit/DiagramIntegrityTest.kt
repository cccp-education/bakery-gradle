package bakery.i18n.audit

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** CHE-I18N-TREE US-1 — the two diagram-integrity signals. */
class DiagramIntegrityTest {
    @Test
    fun `an emptied namespace cannot paint`() {
        val svg = "<svg xmlns='http://www.w3.org/2000/svg'><g xmlns=''><text>x</text></g></svg>"

        assertTrue(DiagramIntegrity.isBlankSvg(svg))
    }

    @Test
    fun `a drawable primitive paints`() {
        assertFalse(DiagramIntegrity.isBlankSvg("<svg xmlns='http://www.w3.org/2000/svg'><text>hi</text></svg>"))
    }

    @Test
    fun `an empty or primitive-less svg is blank`() {
        assertTrue(DiagramIntegrity.isBlankSvg(""))
        assertTrue(DiagramIntegrity.isBlankSvg("<svg xmlns='http://www.w3.org/2000/svg'></svg>"))
    }

    @Test
    fun `a raw plantuml marker is an unconverted block`() {
        assertTrue(DiagramIntegrity.isUnconvertedBlock("<pre>@startuml\nA -> B\n@enduml</pre>"))
        assertFalse(DiagramIntegrity.isUnconvertedBlock("<svg><path/></svg>"))
    }
}
