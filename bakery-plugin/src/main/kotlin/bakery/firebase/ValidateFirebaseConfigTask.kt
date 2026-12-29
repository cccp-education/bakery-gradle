package bakery.firebase

import bakery.FirebaseAuthConfig
import bakery.SecretField
import bakery.llm.LlmService
import bakery.maskSecret
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import kotlinx.coroutines.runBlocking
import org.gradle.api.DefaultTask
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.options.Option
import org.gradle.work.DisableCachingByDefault

/**
 * Tâche Gradle de validation Firebase assistée par IA.
 *
 * Pipeline :
 * ```
 * validateFirebaseConfig → validation mécanique + (optionnel) validation LLM → rapport
 * ```
 *
 * Usage CLI (validation mécanique seule) :
 * ```
 * ./gradlew validateFirebaseConfig
 * ```
 *
 * Usage CLI (validation mécanique + IA) :
 * ```
 * ./gradlew validateFirebaseConfig -Pia.enabled=true
 * ```
 *
 * Usage DSL :
 * ```
 * bakery {
 *     ia { enabled = true }
 * }
 * ```
 *
 * La validation mécanique vérifie :
 * - apiKey format (AIzaSy...)
 * - authDomain format (.firebaseapp.com)
 * - projectId non-vide
 * - Cohérence croisée (authDomain contient projectId)
 *
 * La validation LLM (optionnelle) vérifie :
 * - Cohérence sémantique du bloc firebase
 * - Suggestions (newsletter, analytics)
 */
@DisableCachingByDefault(because = "Validation Firebase — résultat dépendant de la config")
public abstract class ValidateFirebaseConfigTask : DefaultTask() {
    /** Service LLM injectable (null = validation mécanique seule). */
    @get:Internal
    public var llmService: LlmService? = null

    /** Active la validation IA en plus de la validation mécanique. */
    @get:Input
    @get:Optional
    @get:Option(option = "firebaseValidateWithIa", description = "Active la validation IA (true/false)")
    public abstract val validateWithIa: Property<String>

    /** Config Firebase Auth résolue (injection interne). */
    @get:Internal
    public var resolvedAuthConfig: FirebaseAuthConfig? = null

    /** Config Firebase Contact résolue (injection interne). */
    @get:Internal
    public var resolvedContactConfig: bakery.FirebaseContactFormConfig? = null

    init {
        group = "validate"
        description = "Valide la cohérence de la configuration Firebase (mécanique + IA optionnelle)"
        validateWithIa.convention("")
    }

    @TaskAction
    public fun validate() {
        logger.lifecycle("[validateFirebaseConfig] Début de la validation Firebase")

        // 1. Validation mécanique (toujours exécutée)
        val mechanicalResult = validateMechanically()

        // 2. Validation IA (optionnelle)
        val iaResult =
            if (shouldUseIa()) {
                validateWithLlm()
            } else {
                logger.lifecycle("[validateFirebaseConfig] Validation IA désactivée — utilisez -Pia.enabled=true ou dsl ia.enabled=true")
                FirebaseValidationResult()
            }

        // 3. Fusionner les résultats
        val result = mechanicalResult.merge(iaResult)

        // 4. Rapport
        reportResult(result)
    }

    private fun validateMechanically(): FirebaseValidationResult {
        var result = FirebaseValidationResult()

        resolvedAuthConfig?.let { authConfig ->
            val authResult = FirebaseConfigValidator.validateAuthConfig(authConfig)
            result = result.merge(authResult)
            logger.lifecycle(
                "[validateFirebaseConfig] Auth config: {} erreurs, {} avertissements",
                authResult.errors.size,
                authResult.warnings.size,
            )
        }

        resolvedContactConfig?.let { contactConfig ->
            val contactResult = FirebaseConfigValidator.validateContactConfig(contactConfig)
            result = result.merge(contactResult)
            logger.lifecycle(
                "[validateFirebaseConfig] Contact config: {} erreurs, {} avertissements",
                contactResult.errors.size,
                contactResult.warnings.size,
            )
        }

        if (resolvedAuthConfig == null && resolvedContactConfig == null) {
            logger.lifecycle("[validateFirebaseConfig] Aucune configuration Firebase trouvée — rien à valider")
        }

        return result
    }

    private fun shouldUseIa(): Boolean {
        val cliValue = validateWithIa.orNull?.takeIf { it.isNotBlank() }
        if (cliValue != null) return cliValue.toBoolean()
        return false
    }

    private fun validateWithLlm(): FirebaseValidationResult {
        val service =
            llmService
                ?: throw IllegalStateException("Aucun LlmService injecté. Configurez bakery { ia { ... } }.")

        val prompt = buildLlmPrompt()
        val response = runBlocking { service.complete(prompt) }
        return parseLlmResponse(response)
    }

    internal fun buildLlmPrompt(): String =
        buildString {
            appendLine("Tu es un expert Firebase. Valide la configuration Firebase suivante.")
            appendLine("Vérifie la cohérence entre les champs et suggère des améliorations si nécessaire.")
            appendLine()
            resolvedAuthConfig?.let { auth ->
                appendLine("[Firebase Auth]")
                appendLine("apiKey: ${maskSecret(SecretField.ApiKey(auth.apiKey))}")
                appendLine("authDomain: ${auth.authDomain}")
                appendLine("projectId: ${auth.projectId}")
            }
            resolvedContactConfig?.let { contact ->
                appendLine("[Firebase Contact Form]")
                appendLine("projectId: ${contact.project.projectId}")
                appendLine("apiKey: ${maskSecret(SecretField.ApiKey(contact.project.apiKey))}")
                appendLine("firestore.contacts: ${contact.firestore.contacts.name}")
                appendLine("firestore.messages: ${contact.firestore.messages.name}")
            }
            appendLine()
            appendLine("Réponds au format JSON strict :")
            appendLine("""{"errors": [{"field": "...", "message": "..."}], "warnings": [{"field": "...", "message": "..."}]}""")
            appendLine("Si tout est cohérent, retourne des listes vides.")
        }

    internal fun parseLlmResponse(response: String): FirebaseValidationResult {
        val jsonBlock =
            response
                .substringAfter("{")
                .substringBeforeLast("}")
                .let { "{$it}" }
        return jacksonObjectMapper().readValue(jsonBlock)
    }

    private fun reportResult(result: FirebaseValidationResult) {
        if (result.errors.isEmpty() && result.warnings.isEmpty()) {
            logger.lifecycle("[validateFirebaseConfig] ✅ Configuration Firebase valide — aucune erreur ni avertissement")
            return
        }

        if (result.warnings.isNotEmpty()) {
            logger.lifecycle("[validateFirebaseConfig] ⚠️ Avertissements :")
            result.warnings.forEach { w ->
                logger.lifecycle("  - {} : {}", w.field, w.message)
            }
        }

        if (result.errors.isNotEmpty()) {
            logger.lifecycle("[validateFirebaseConfig] ❌ Erreurs :")
            result.errors.forEach { e ->
                logger.lifecycle("  - {} : {}", e.field, e.message)
            }
            throw IllegalStateException(
                "Configuration Firebase invalide : ${result.errors.size} erreur(s). " +
                    result.errors.joinToString("; ") { "${it.field}: ${it.message}" },
            )
        }
    }
}
