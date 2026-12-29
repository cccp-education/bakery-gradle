package bakery.intention

import arrow.core.Either
import arrow.core.left
import arrow.core.right

public sealed class ResolveIntentionError {
    public abstract val cliFlag: String
    public abstract val dslPath: String

    public abstract fun toException(): IllegalArgumentException

    public data class MissingRequiredField(
        override val cliFlag: String,
        override val dslPath: String,
    ) : ResolveIntentionError() {
        override fun toException(): IllegalArgumentException =
            IllegalArgumentException(
                "Aucune valeur spécifiée. Utilisez $cliFlag=\"...\" ou configurez $dslPath",
            )
    }
}

public object ResolveIntention {
    public fun fromCli(
        cli: String?,
        dsl: String?,
        default: String,
    ): String = cli.firstNotBlank() ?: dsl.firstNotBlank() ?: default

    public fun fromCliNullable(
        cli: String?,
        dsl: String?,
    ): String? = cli.firstNotBlank() ?: dsl.firstNotBlank()

    public fun fromCliRequired(
        cli: String?,
        dsl: String?,
        error: ResolveIntentionError,
    ): Either<ResolveIntentionError, String> {
        val resolved = cli.firstNotBlank() ?: dsl.firstNotBlank()
        return resolved?.right() ?: error.left()
    }

    public fun fromCliList(
        cli: String?,
        dsl: List<String>?,
        default: List<String>,
    ): List<String> {
        val parsed =
            cli
                ?.takeIf { it.isNotBlank() }
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
        return parsed ?: dsl ?: default
    }

    public fun fromCliBoolean(
        cli: String?,
        dsl: Boolean?,
        default: Boolean,
    ): Boolean = cli?.takeIf { it.isNotBlank() }?.toBooleanStrictOrNull() ?: dsl ?: default

    private fun String?.firstNotBlank(): String? = this?.takeIf { it.isNotBlank() }
}
