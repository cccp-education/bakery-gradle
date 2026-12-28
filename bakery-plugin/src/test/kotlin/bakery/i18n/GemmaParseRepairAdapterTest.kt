package bakery.i18n

import bakery.llm.FakeLlmService
import bakery.llm.LlmService
import education.cccp.document.translation.ParseDiagnostic
import education.cccp.document.translation.ParseRepairResult
import education.cccp.document.translation.ParseSeverity
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * US-5 (suite) DOC-TRANSLATION-PIPELINE — the gemma4 parse-repair adapter. A
 * fake [LlmService] stands in for the model: no network.
 */
class GemmaParseRepairAdapterTest {
    private fun diagnostics() =
        listOf(
            ParseDiagnostic(
                line = 6,
                construct = "unclosed-source",
                expected = "a closing ---- delimiter",
                snippet = "[source,kotlin]",
                severity = ParseSeverity.ERROR,
            ),
        )

    private fun adapter(response: String) = GemmaParseRepairAdapter(FakeLlmService(response))

    private fun throwingAdapter(message: String) =
        GemmaParseRepairAdapter(
            object : LlmService {
                override suspend fun complete(prompt: String): String = throw RuntimeException(message)
            },
        )

    @Test
    fun `a JSON patch is parsed`() {
        val result =
            adapter(
                """{"edits":[{"line":6,"operation":"INSERT","expectedConstruct":"unclosed-source","replacement":"----"}]}""",
            ).propose("src", diagnostics())

        val patch = assertIs<ParseRepairResult.Patch>(result)
        assertEquals(1, patch.edits.size)
        assertEquals(6, patch.edits.single().line)
    }

    @Test
    fun `a fenced JSON patch is unwrapped`() {
        val result =
            adapter(
                "```json\n{\"edits\":[{\"line\":6,\"operation\":\"INSERT\",\"expectedConstruct\":\"unclosed-source\",\"replacement\":\"----\"}]}\n```",
            ).propose("src", diagnostics())

        assertIs<ParseRepairResult.Patch>(result)
    }

    @Test
    fun `an empty edits array is no-repair`() {
        val result = adapter("""{"edits":[]}""").propose("src", diagnostics())

        assertIs<ParseRepairResult.NoRepair>(result)
    }

    @Test
    fun `a blank response is a failure`() {
        val result = adapter("   ").propose("src", diagnostics())

        assertIs<ParseRepairResult.Failure>(result)
    }

    @Test
    fun `a provider exception is a failure`() {
        val adapter = throwingAdapter("quota exceeded")

        val result = adapter.propose("src", diagnostics())

        val failure = assertIs<ParseRepairResult.Failure>(result)
        assertTrue(failure.reason.contains("quota"))
    }

    @Test
    fun `malformed JSON is a failure`() {
        val result = adapter("not json").propose("src", diagnostics())

        assertIs<ParseRepairResult.Failure>(result)
    }
}
