package bakery.i18n.audit

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CHE-I18N-QUALITY US-20 — the article analogue of bakery.i18n.VisibleTextExtractor.
 *
 * The deployment contract compares a variant article to its French source
 * **byte for byte**. That rule is dead on the real corpus: `injectRtlDirection`
 * injects `:jbake-lang:` into every variant article, and the delta always
 * rewrites the frontmatter — no variant is ever byte-identical to the reference
 * (measured 0/111 for every language), so a variant that kept whole French
 * paragraphs is silently accepted.
 *
 * This extractor yields the *paragraphs* of an AsciiDoc article that carry
 * French prose, so the contract can catch the residue the way it catches a
 * partial template ([DeploymentContract.UNTRANSLATED_TEXT]).
 *
 * It must ignore everything that is not editorial prose: frontmatter, comments,
 * block attributes, block titles, delimited code/listing/table blocks, table
 * rows and block macros (`image::`, `include::`). A technology name or a line
 * without a French function word is never prose.
 */
class ArticleProseExtractorTest {

    @Test
    fun `extracts a french paragraph`() {
        val article =
            """
            = Mon article
            @CherOliv
            :jbake-type: post

            Dans un projet piloté par Gradle, il est plus agréable d'avoir la
            visibilité sur tous les dossiers participant au développement.
            """.trimIndent()

        val paragraphs = ArticleProseExtractor.extract(article)

        assertEquals(
            listOf("Dans un projet piloté par Gradle, il est plus agréable d'avoir la visibilité sur tous les dossiers participant au développement."),
            paragraphs,
        )
    }

    @Test
    fun `joins continuation lines into one paragraph`() {
        val article =
            """
            = Mon article

            Il est plus agréable d'avoir la visibilité sur tous les dossiers +
            participant au développement de l'application, +
            comme des dossiers de ressources.
            """.trimIndent()

        val paragraphs = ArticleProseExtractor.extract(article)

        assertEquals(1, paragraphs.size, "The continuation lines must form one paragraph: $paragraphs")
        assertTrue(paragraphs.single().contains("comme des dossiers de ressources"))
    }

    @Test
    fun `ignores frontmatter comments block attributes and titles`() {
        val article =
            """
            = Mon article
            @CherOliv
            :jbake-tags: blog, méthodologie

            // un commentaire avec des mots français pourtant
            [source,groovy,numbered]
            .Un titre de bloc qui est en français
            """.trimIndent()

        assertTrue(ArticleProseExtractor.extract(article).isEmpty(), "Only editorial prose must be extracted")
    }

    @Test
    fun `ignores delimited code and table blocks`() {
        val article =
            """
            = Mon article

            [source,groovy]
            ----
            // le code contient de la prose française dans un commentaire
            def uneVariable = "du texte en français ici"
            ----

            |===
            | une cellule en français | une autre
            |===

            Le vrai paragraphe français de l'article est celui-ci.
            """.trimIndent()

        val paragraphs = ArticleProseExtractor.extract(article)

        assertEquals(
            listOf("Le vrai paragraphe français de l'article est celui-ci."),
            paragraphs,
            "Code and tables must never be extracted",
        )
    }

    @Test
    fun `ignores block macros such as image and include`() {
        val article =
            """
            = Mon article

            image::definir_projet.png[definir la gestion de projet]
            include::un_fichier_avec_du_texte.adoc[]
            """.trimIndent()

        assertTrue(
            ArticleProseExtractor.extract(article).isEmpty(),
            "A block macro is not editorial prose",
        )
    }

    @Test
    fun `a delimiter used as a heading underline does not open a block`() {
        // `----` / `====` underline a setext heading; treating them as a block
        // delimiter flips the block state for the rest of the file and leaks
        // PlantUML content (`note right: …`) into the prose.
        val article =
            """
            = Mon article

            Ma section
            ----------

            Le paragraphe français qui suit la section.
            """.trimIndent()

        val paragraphs = ArticleProseExtractor.extract(article)

        assertEquals(
            listOf("Le paragraphe français qui suit la section."),
            paragraphs,
            "A heading underline must never open a block: $paragraphs",
        )
    }

    @Test
    fun `ignores plantuml block content even when a heading underline follows`() {
        val article =
            """
            = Mon article

            [plantuml, format=svg]
            ----
            @startuml
            note right: L'agent est une page blanche dans la session
            @enduml
            ----

            Une section
            -----------

            Le vrai paragraphe français de l'article.
            """.trimIndent()

        val paragraphs = ArticleProseExtractor.extract(article)

        assertEquals(
            listOf("Le vrai paragraphe français de l'article."),
            paragraphs,
            "PlantUML content must never be extracted: $paragraphs",
        )
    }

    @Test
    fun `ignores a code block whose title sits between the attribute and the delimiter`() {
        val article =
            """
            = Mon article

            [source,css]
            .Fichier: styles.css
            ----
            /* La version finale, légèrement plus compacte */
            .navbar-nav .nav-link {
                font-size: 0.9rem;
            }
            ----

            Le vrai paragraphe français de l'article.
            """.trimIndent()

        assertEquals(
            listOf("Le vrai paragraphe français de l'article."),
            ArticleProseExtractor.extract(article),
            "A block title must not prevent the delimiter from opening the block",
        )
    }

    @Test
    fun `ignores a block whose attribute line is prefixed with hashes`() {
        val article =
            """
            = Mon article

            ## [source,plantuml]
            ----
            @startuml
            note right: L'agent est une page blanche
            @enduml
            ----

            Le vrai paragraphe français de l'article.
            """.trimIndent()

        assertEquals(
            listOf("Le vrai paragraphe français de l'article."),
            ArticleProseExtractor.extract(article),
            "A hashed attribute line must open a block",
        )
    }

    @Test
    fun `ignores plantuml content even when the article forgets the opening delimiter`() {
        // Real corpus (article 0079): `[source,plantuml]` is written hash-prefixed
        // and the `----` delimiter is missing before `@startuml`, so the diagram
        // is only bounded by its own `@start`/`@end` markers.
        val article =
            """
            = Mon article

            ## [source,plantuml]

            @startuml
            note right: L'agent est une page blanche dans la session
            rectangle "Gradle Build Process" { component "buildSrc" as BS }
            ## @enduml

            -----

            Le vrai paragraphe français de l'article.
            """.trimIndent()

        assertEquals(
            listOf("Le vrai paragraphe français de l'article."),
            ArticleProseExtractor.extract(article),
            "A PlantUML diagram is not editorial prose",
        )
    }

    @Test
    fun `ignores asciidoc headings at every level`() {
        val article =
            """
            = Mon article

            == Cadrez le projet avec votre équipe

            === Analyser et recueillir les besoins

            ==== Formuler les objectifs et livrables
            """.trimIndent()

        assertTrue(
            ArticleProseExtractor.extract(article).isEmpty(),
            "A heading is not a prose paragraph: ${ArticleProseExtractor.extract(article)}",
        )
    }

    @Test
    fun `never reports a line without a french function word`() {
        val article =
            """
            = Mon article

            Gradle SpringBoot React Node.js TypeScript
            """.trimIndent()

        assertTrue(
            ArticleProseExtractor.extract(article).isEmpty(),
            "A technology list is language-neutral",
        )
    }
}
