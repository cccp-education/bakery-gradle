package bakery.site.structure

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator
import com.fasterxml.jackson.module.kotlin.registerKotlinModule

/**
 * BKY-SITE-STRUCTURES SS-1 — YAML codec for [SiteStructureModel].
 *
 * Unlike the tolerant tree codec, the structure model is a **contract**:
 * unknown properties are rejected so a typo in `site.model.yml` fails loudly
 * instead of being silently ignored.
 */
public object SiteStructureYaml {
    private val mapper: ObjectMapper by lazy {
        YAMLFactory()
            .disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER)
            .disable(YAMLGenerator.Feature.USE_NATIVE_TYPE_ID)
            .enable(YAMLGenerator.Feature.MINIMIZE_QUOTES)
            .let(::ObjectMapper)
            .registerKotlinModule()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
    }

    public fun parse(text: String): SiteStructureModel = mapper.readValue(text, SiteStructureModel::class.java)

    public fun parseOrNull(text: String?): SiteStructureModel? =
        if (text.isNullOrBlank()) {
            null
        } else {
            try {
                parse(text)
            } catch (_: Exception) {
                null
            }
        }

    public fun serialize(model: SiteStructureModel): String = mapper.writeValueAsString(model)
}
