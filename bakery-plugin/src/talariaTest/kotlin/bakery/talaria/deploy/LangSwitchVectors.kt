package bakery.talaria.deploy

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File

/**
 * BKY-LANG-NAV-7 — the shared same-page language vectors, as consumed by the
 * talaria host.
 *
 * The fixture is the *same* file the bakery Kotlin host
 * (`bakery.langswitch.LangSwitchPath`) and the bakery JS host
 * (`lang-switch.js`) replay (`bakery/langswitch/lang-switch-path-vectors.json`).
 * It is pinned here as a test resource so the anti split-brain replay runs in the
 * site's own CI (which has no `foundry/` checkout). [LangSwitchVectorsDriftGuard]
 * asserts this copy stays byte-identical to the bakery source whenever that
 * source is reachable, so the snapshot can never silently fork.
 */
data class LangSwitchVector(
    val name: String,
    val currentPageUri: String,
    val currentLang: String,
    val targetLang: String,
    val defaultLang: String,
    val expected: String,
    val existingPages: List<String>?,
)

object LangSwitchVectors {
    /** Path of the canonical fixture inside the bakery workspace repository. */
    const val BAKERY_SOURCE =
        "/home/cheroliv/workspace/foundry/public/bakery-gradle/bakery-plugin/" +
            "src/main/resources/bakery/langswitch/lang-switch-path-vectors.json"

    private const val RESOURCE = "bakery/langswitch/lang-switch-path-vectors.json"

    fun load(): List<LangSwitchVector> {
        val root: JsonNode = readTree()
        return root["vectors"].map { vector ->
            LangSwitchVector(
                name = vector["name"].asText(),
                currentPageUri = vector["currentPageUri"].asText(),
                currentLang = vector["currentLang"].asText(),
                targetLang = vector["targetLang"].asText(),
                defaultLang = vector["defaultLang"].asText(),
                expected = vector["expected"].asText(),
                existingPages =
                    vector["existingPages"]
                        ?.takeIf { it.isArray }
                        ?.map { it.asText() },
            )
        }
    }

    fun defaultLanguage(): String = readTree()["defaultLanguage"].asText()

    /** The raw pinned bytes, for the drift guard. */
    fun rawBytes(): ByteArray =
        LangSwitchVectors::class.java.classLoader
            .getResourceAsStream(RESOURCE)!!
            .use { it.readBytes() }

    private fun readTree(): JsonNode =
        LangSwitchVectors::class.java.classLoader
            .getResourceAsStream(RESOURCE)!!
            .use { ObjectMapper().readTree(it) }

    /** The canonical bakery source file, or null when the workspace is not checked out. */
    fun bakerySourceFile(): File? = File(BAKERY_SOURCE).takeIf { it.isFile }
}
