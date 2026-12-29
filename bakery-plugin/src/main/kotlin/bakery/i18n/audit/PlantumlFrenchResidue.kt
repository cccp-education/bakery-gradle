package bakery.i18n.audit

import bakery.i18n.repair.PlantumlProseFragmentExtractor

/**
 * BKY-SITE-STRUCTURES / US-9d-3 — detects a **reference-language residue** in a
 * translated PlantUML block.
 *
 * The translation store says `TRANSLATED` even when a diagram label is still
 * French (`Lance le terminal`, `Tous modèles`, `128 Go unifié`, a legend cell
 * `|= Couleur |= Projet |`). The delta never revisits it. This detector compares
 * the variant prose fragments to the reference source and flags:
 *
 *  - a French-specific content word (`couleur`, `fichier`, `modèle`, `données`…);
 *  - two French stopwords (`le`, `les`, `pour`, `avec`…);
 *  - one French stopword when the fragment is **byte-identical to the source**
 *    (an untouched French label);
 *  - for English only, one unambiguous French stopword (partial residue).
 *
 * Conservative by design: code/identifiers have no French marker and are never
 * flagged. Pure function: texts in, boolean out.
 */
public object PlantumlFrenchResidue {
    public fun hasResidue(
        sourceText: String,
        variantText: String,
        language: String,
        referenceLanguage: String = "fr",
    ): Boolean {
        if (language == referenceLanguage) return false
        // A salt tree is a literal UI sketch (`+ projet-jbake`): its tokens are
        // structural, never prose. The port deliberately preserves it.
        if (isSalt(sourceText) || isSalt(variantText)) return false
        val sourceFragments = PlantumlProseFragmentExtractor.of(sourceText)
        val variantFragments = PlantumlProseFragmentExtractor.of(variantText)

        return variantFragments.any { fragment ->
            // A two-letter language code used as a folder (`en/`, `fr/`) is code,
            // not the French preposition `en`.
            if (isLanguageCode(fragment)) return@any false
            val tokens = tokenize(fragment)
            when {
                tokens.any { it in STRONG_FRENCH } -> true
                tokens.count { it in CORE_FRENCH } >= 2 -> true
                tokens.count { it in CORE_FRENCH } == 1 && fragment in sourceFragments -> true
                language == ENGLISH && tokens.any { it in ENGLISH_SINGLE_CORE } -> true
                else -> false
            }
        }
    }

    private fun isSalt(text: String): Boolean = text.contains("@startsalt", ignoreCase = true) || text.contains("@endsalt", ignoreCase = true)

    /** `en`, `fr`, `en/`, `fr/` — a language code is not a French stopword. */
    private fun isLanguageCode(fragment: String): Boolean = LANGUAGE_CODE.matches(fragment.trim())

    private val LANGUAGE_CODE = Regex("""[a-z]{2}/?""")

    /**
     * Code-shaped tokens are not prose. A file name or a path may contain a French
     * word (`portfolio/nouveau-projet.adoc`, `autre_fichier.txt`) while the port
     * deliberately protects it (Ink Economy: a path is never translated). Masking
     * these tokens before the French check removes a false positive that no
     * translation run can ever converge — the block was re-opened forever.
     */
    private val CODE_TOKEN =
        Regex(
            """\b[\w.-]+\.(?:adoc|md|json|ya?ml|toml|gradle|kts|kt|java|xml|properties|""" +
                """png|svg|mp4|webm|sh|txt|sql|html|css|js|ts|puml|pdf|epub)\b""" +
                """|(?:\.{1,2}/|/)[\w./-]+|\b[\w-]+/[\w./-]+""",
            RegexOption.IGNORE_CASE,
        )

    private fun tokenize(fragment: String): List<String> =
        CODE_TOKEN
            .replace(fragment, " ")
            .lowercase()
            .split(FRENCH_TOKEN_SEPARATOR)
            .filter { it.isNotBlank() }

    private val FRENCH_TOKEN_SEPARATOR = Regex("""[^\p{L}']+""")

    private const val ENGLISH = "en"

    /** Unmistakable French content words (accents or French-only spelling). */
    private val STRONG_FRENCH =
        setOf(
            "couleur",
            "couleurs",
            "projet",
            "projets",
            "modèle",
            "modèles",
            "fichier",
            "fichiers",
            "dépendance",
            "dépendances",
            "contexte",
            "contextes",
            "règle",
            "règles",
            "utilisateur",
            "utilisateurs",
            "développeur",
            "développeurs",
            "gouvernance",
            "mémoire",
            "données",
            "réseau",
            "réseaux",
            "sécurité",
            "qualité",
            "moteur",
            "moteurs",
            "outil",
            "outils",
            "arête",
            "arêtes",
            "nœud",
            "nœuds",
            "créé",
            "créer",
            "créés",
            "généré",
            "générer",
            "générés",
            "supprimé",
            "supprimer",
            "supprimés",
            "ajouté",
            "ajouter",
            "ajoutés",
            "modifié",
            "modifier",
            "modifiés",
            "lancé",
            "lancer",
            "lancés",
            "exécuté",
            "exécuter",
            "exécutés",
            "affiché",
            "afficher",
            "affichés",
            "aujourd'hui",
            "honnêteté",
            "plutôt",
            "unifié",
            "unifiée",
            "unifiés",
            "unifiées",
            "aucun",
            "aucune",
            "chaque",
            "plusieurs",
            "même",
            "mêmes",
            "avec",
            "pour",
            "dans",
            "sur",
            "sous",
            "entre",
            "vers",
            "chez",
            "sans",
            "selon",
            "lors",
            "pendant",
            "depuis",
            "avant",
            "après",
            "encore",
            "déjà",
            "toujours",
            "jamais",
            "souvent",
            "parfois",
            "toutes",
            "tous",
            // Common diagram/mindmap/use-case words observed in the corpus.
            "syntaxe",
            "titres",
            "listes",
            "tableaux",
            "extensions",
            "blocs",
            "contenu",
            "diagramme",
            "diagrammes",
            "schéma",
            "schémas",
            "exemple",
            "exemples",
            "étape",
            "étapes",
            "scénario",
            "scénarios",
            "rédiger",
            "générer",
            "publier",
            "inclut",
            "inclure",
        )

    /** French stopwords; several are ambiguous in other Romance/Germanic languages. */
    private val CORE_FRENCH =
        setOf(
            "le",
            "la",
            "les",
            "des",
            "du",
            "de",
            "pour",
            "avec",
            "dans",
            "sur",
            "est",
            "sont",
            "une",
            "un",
            "et",
            "ou",
            "qui",
            "que",
            "au",
            "aux",
            "ce",
            "cette",
            "ces",
            "nous",
            "vous",
            "il",
            "elle",
            "ils",
            "elles",
            "pas",
            "plus",
            "moins",
            "être",
            "avoir",
            "fait",
            "faire",
            "tout",
            "tous",
            "toutes",
            "en",
            "y",
            "dont",
            "où",
            "mais",
            "donc",
            "ni",
            "car",
        )

    /** Unambiguous French stopwords usable alone on an English variant. */
    private val ENGLISH_SINGLE_CORE =
        setOf(
            "le",
            "les",
            "des",
            "du",
            "pour",
            "avec",
            "dans",
            "sur",
            "est",
            "sont",
            "une",
            "qui",
            "que",
            "au",
            "aux",
            "cette",
            "ces",
            "nous",
            "vous",
            "elle",
            "ils",
            "elles",
            "moins",
            "être",
            "avoir",
            "fait",
            "faire",
            "tout",
            "tous",
            "toutes",
            "dont",
            "où",
            "mais",
            "donc",
            "ni",
            "car",
        )
}
