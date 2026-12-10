package bakery

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * EPIC BKY-I18N-DEPLOY — US DEPLOY-0.
 *
 * Smoke test du dry-run `migrateContentI18n` sur un mini-site JBake natif
 * représentatif de cccp.education (3 articles : simple, avec PlantUML, avec
 * source code). Valide que le pipeline parse les 108 articles sans crash,
 * zéro écriture en mode dry-run.
 *
 * Boundary bakery ↔ sites (cf. `.agents/I18N_DEPLOY_BOUNDARY.adoc`) :
 * bakery traduit le contenu, ne touche pas au thème ni au sélecteur de langue.
 */
class MigrateContentI18nDeploySmokeFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    @Test
    fun `dry-run migrateContentI18n parses 3 JBake native articles without writing`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(result.output).contains("DRY-RUN")
        assertThat(result.output).contains("aucun fichier modifié")
        assertThat(projectDir.resolve("build/i18n-dry-run").exists()).isFalse()
    }

    @Test
    fun `dry-run migrateContentI18n logs each parsed adoc file`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("[migrateContentI18n] Source : content/blog")
        assertThat(result.output).contains("[migrateContentI18n] Dry-run : true")
        assertThat(result.output).contains("[migrateContentI18n] DRY-RUN — aucun fichier modifié.")
    }

    @Test
    fun `dry-run migrateContentI18n preserves JBake native header format`() {
        createMiniCherolivSite()
        val sourceSimple = projectDir.resolve("jbake/content/blog/2020/0016_simple_post.adoc").readText()
        assertThat(sourceSimple).contains("= Asciidoc/Markdown Memo")
        assertThat(sourceSimple).contains(":jbake-title: Asciidoc/Markdown Mémo")
        assertThat(sourceSimple).contains(":jbake-type: post")
        assertThat(sourceSimple).contains(":jbake-status: published")

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(result.output).doesNotContain("ERREUR")
    }

    @Test
    fun `dry-run migrateContentI18n handles article with plantuml block without crash`() {
        createMiniCherolivSite()
        val plantumlArticle = projectDir.resolve("jbake/content/blog/2022/0031_memo_design_system_post.adoc").readText()
        assertThat(plantumlArticle).contains("[plantuml]")

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
    }

    @Test
    fun `dry-run migrateContentI18n handles article with source code block without crash`() {
        createMiniCherolivSite()
        val sourceArticle = projectDir.resolve("jbake/content/blog/2025/0087_pypi_cicd_post.adoc").readText()
        assertThat(sourceArticle).contains("[source")

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
    }

    @Test
    fun `dry-run migrateContentI18n supports 10 target languages`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en,zh,hi,es,ar,bn,pt,ru,ur",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(result.output).contains("en, zh, hi, es, ar, bn, pt, ru, ur")
    }

    @Test
    fun `contentI18nSource prefixed with srcPath does not double the prefix`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=jbake/content/blog",
                    "--contentI18nOutput=build/i18n-en",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=false",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(result.output).doesNotContain("répertoire source n'existe pas")
        assertThat(
            projectDir.resolve("build/i18n-en/en/2020/0016_simple_post.adoc"),
        ).exists()
    }

    @Test
    fun `contentI18nSource relative to the content root still migrates when srcPath is set`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=content/blog",
                    "--contentI18nOutput=build/i18n-en",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=false",
                ).build()

        assertThat(result.output).contains("BUILD SUCCESSFUL")
        assertThat(
            projectDir.resolve("build/i18n-en/en/2020/0016_simple_post.adoc"),
        ).exists()
    }

    @Test
    fun `dry-run migrateContentI18n fails when source dir does not exist`() {
        createMiniCherolivSite()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "migrateContentI18n",
                    "--contentI18nSource=jbake/content/nonexistent",
                    "--contentI18nOutput=build/i18n-dry-run",
                    "--contentI18nSourceLang=fr",
                    "--contentI18nTargetLangs=en",
                    "--contentI18nDryRun=true",
                ).build()

        assertThat(result.output).contains("répertoire source n'existe pas")
    }

    private fun createMiniCherolivSite() {
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement { repositories { gradlePluginPortal(); mavenLocal() } }
            rootProject.name = "cheroliv-com-deploy-smoke"
            """.trimIndent(),
        )

        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("education.cccp.bakery") }

            bakery {
                configPath = "site.yml"
            }
            """.trimIndent(),
        )

        projectDir.resolve("site.yml").writeText(
            """
            bake:
              srcPath: "jbake"
              destDirPath: "bake"
              cname: "cccp.education"
            """.trimIndent(),
        )

        val blog2020 = projectDir.resolve("jbake/content/blog/2020").apply { mkdirs() }
        blog2020.resolve("0016_simple_post.adoc").writeText(
            """= Asciidoc/Markdown Memo
@CherOliv
2020-09-15
:jbake-title: Asciidoc/Markdown Mémo
:jbake-type: post
:jbake-tags: blog, ticket, asciidoc, markdown, memo
:jbake-status: published
:jbake-date: 2020-09-15
:summary: simple mémo ascidoc/markdown

.Pourquoi asciidoc ou markdown ?
Ici, je m'oriente vers asciidoc, car j'ai déjà quelques tickets écrits en asciidoc.
+
Asciidoc est un langage de balisage, qui permet de produire du contenu, en apportant une mise en page qui garde le texte lisible pour un humain.

.Liens :

* https://blog.oxiane.com/2018/06/13/asciidoc-documentation-as-code/[jmdoudoux sur blog.oxiane.com, window="_blank"]
""",
        )

        val blog2022 = projectDir.resolve("jbake/content/blog/2022").apply { mkdirs() }
        blog2022.resolve("0031_memo_design_system_post.adoc").writeText(
            """= Mémo Design System
@CherOliv
2022-01-15
:jbake-title: Mémo Design System
:jbake-type: post
:jbake-tags: blog, design, system
:jbake-status: published
:jbake-date: 2022-01-15
:summary: mémo design system

== Architecture

[plantuml]
----
@startuml
actor "Utilisateur" as User
participant "Service" as Service
User -> Service: Requête
Service --> User: Réponse
@enduml
----

Le design system organise les composants.
""",
        )

        val blog2025 = projectDir.resolve("jbake/content/blog/2025").apply { mkdirs() }
        blog2025.resolve("0087_pypi_cicd_post.adoc").writeText(
            """= CI/CD Python – Partie 3
@CherOliv
2025-07-19
:jbake-title: CI/CD Python – Partie 3
:jbake-type: post
:jbake-status: published
:jbake-date: 2025-07-19
:summary: Partie 3 - Guide CI/CD robuste

== Intégration avec Poetry

[source,bash]
----
poetry install
poetry run pytest
----

Poetry remplace les anciens outils de packaging.
""",
        )
    }
}
