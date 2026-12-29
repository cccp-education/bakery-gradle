package bakery.i18n

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import education.cccp.document.translation.validation.PlantUmlValidationReportEntry
import education.cccp.document.translation.validation.TableValidationReportEntry

@JsonInclude(JsonInclude.Include.NON_NULL)
public data class ValidationReport(
    val table: List<TableValidationReportEntry>,
    val plantUml: List<PlantUmlValidationReportEntry>,
) {
    public fun toJson(): String {
        val mapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)
        return mapper.writeValueAsString(this)
    }
}
