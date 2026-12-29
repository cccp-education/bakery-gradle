package bakery.i18n

import bakery.llm.LlmService
import education.cccp.document.translation.ParseDiagnostic
import education.cccp.document.translation.ParseRepairPort
import education.cccp.document.translation.ParseRepairPrompt
import education.cccp.document.translation.ParseRepairResult
import kotlinx.coroutines.runBlocking

/**
 * US-5 (suite) DOC-TRANSLATION-PIPELINE — the `gemma4` parse-repair adapter.
 *
 * Implements the `document` port [ParseRepairPort] on top of the bakery
 * [LlmService]. The assistant **proposes** a JSON patch; it never sees or returns
 * AsciiDoc structure as prose. [ParseRepairPrompt] owns the strict prompt + JSON
 * codec, and `document.ParseRepairValidator` re-parses/re-validates the patch
 * (the adapter has no authority over the tree).
 *
 * The model is opt-in: the orchestrator only constructs this adapter when the
 * pilot enables parse repair (`ia.parseRepairEnabled`), so no LLM call happens on
 * the default path.
 */
public class GemmaParseRepairAdapter(
    private val llm: LlmService,
) : ParseRepairPort {
    override fun propose(
        source: String,
        diagnostics: List<ParseDiagnostic>,
    ): ParseRepairResult {
        val prompt = ParseRepairPrompt.build(source, diagnostics)
        val raw =
            try {
                runBlocking { llm.complete(prompt) }
            } catch (e: Exception) {
                return ParseRepairResult.Failure(e.message ?: "LLM call failed")
            }
        val cleaned = stripFence(raw).trim()
        if (cleaned.isBlank()) return ParseRepairResult.Failure("LLM returned a blank response")
        if (LlmResponseQuality.isRefusalOrMeta(cleaned, source)) {
            return ParseRepairResult.Failure("LLM returned a refusal/meta response instead of a patch")
        }
        return ParseRepairPrompt.parse(cleaned)
    }

    /**
     * Some providers wrap JSON in a markdown fence. Unwrap only that wrapper; the
     * payload itself stays unchanged so the strict JSON codec remains the
     * authority.
     */
    private fun stripFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val body = trimmed.substring(firstNewline + 1)
        val closing = body.lastIndexOf("```")
        return if (closing >= 0) body.substring(0, closing) else body
    }
}
