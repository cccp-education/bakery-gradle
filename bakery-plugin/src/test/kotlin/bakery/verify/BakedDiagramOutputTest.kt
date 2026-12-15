package bakery.verify

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * SS-7-5 — the baked diagram contract: a page is degraded when its reference has
 * a real `[plantuml]` block and its baked HTML still carries `@startuml`; a
 * `[source,plantuml]` example is never flagged.
 */
class BakedDiagramOutputTest {
    @TempDir
    lateinit var dir: File

    private fun write(
        relative: String,
        text: String,
    ) {
        dir.resolve(relative).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }

    @Test
    fun `a page with a real plantuml block rendered as raw startuml is degraded`() {
        write("ref/post.adoc", "= Post\n\n[plantuml]\n@startuml\nA -> B\n@enduml\n")
        write("bake/en/post.html", "<pre>@startuml\nA -> B</pre>")

        assertThat(BakedDiagramOutput.degradedPages(dir.resolve("bake"), "en", dir.resolve("ref")))
            .containsExactly("post.html")
    }

    @Test
    fun `a source plantuml example is never flagged`() {
        write("ref/example.adoc", "= Ex\n\n[source,plantuml]\n----\n@startuml\n@enduml\n----\n")
        write("bake/en/example.html", "<pre>@startuml</pre>")

        assertThat(BakedDiagramOutput.degradedPages(dir.resolve("bake"), "en", dir.resolve("ref"))).isEmpty()
    }

    @Test
    fun `isUnconvertedBlock detects the marker`() {
        assertThat(BakedDiagramOutput.isUnconvertedBlock("<pre>@startuml</pre>")).isTrue()
        assertThat(BakedDiagramOutput.isUnconvertedBlock("<svg><path/></svg>")).isFalse()
    }
}
