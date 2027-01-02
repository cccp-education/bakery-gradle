import com.github.gradle.node.npm.task.NpxTask
import org.gradle.api.Action
import org.gradle.api.file.DuplicatesStrategy.EXCLUDE
import org.gradle.api.tasks.testing.TestFilter
import org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
import java.time.Duration

// CNV-16 — single source of truth for the BOM platform version
// (gradle.properties `workspaceBomVersion`) : the catalog comes from JitPack,
// the platform stays on the last Maven Central release.
val workspaceBomVersion: String =
    providers.gradleProperty("workspaceBomVersion").orNull?.takeIf { it.isNotBlank() }
        ?: error("workspaceBomVersion is missing from gradle.properties")

// GBL-014 — the publication channel is a build property, never a branch.
// `jitpack` (default): coordinates come from the JitPack-projected `ws` catalog,
// and no `platform(...)` is declared. `central`: the real Central BOM is a
// platform. The JitPack BOM POM is never imported as a platform (its relabel
// loses `dependencyManagement` and the module metadata).
val publicationChannel: String =
    providers.gradleProperty("channel").getOrElse("central")
val centralChannel = publicationChannel == "central"

plugins {
    `java-library`
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.publish)
    id("org.jetbrains.kotlinx.kover")
    alias(libs.plugins.node.gradle)
    // CNV-27 — ergonomic components facade: gradle-plugin, publishing, quality,
    // lint, kover and hygiene composed from the conventions source tree.
    id("education.cccp.build.components.plugin")
    // GBL-019 US-6 — deliverable smoke (usable baked site, @Tag("smoke"), never in check).
    id("education.cccp.build.smoke")
    // CNV-20.7 — shard coverage guard (only the guard is used: custom cucumber tasks).
    id("education.cccp.build.cucumber")
}

// CNV-HYG-3 — the plugin is built either autonomously (root = bakery-plugin)
// or from the repository root (`include(":bakery-plugin")`); the `.github/`
// tree and `CHANGELOG.md` live at the repository root.
val repositoryRoot: File =
    if (rootProject.projectDir.name == "bakery-plugin") {
        rootProject.projectDir.parentFile
    } else {
        rootProject.projectDir
    }
cucumberConventions {
    configureSourceSets = false
    configureTestDependencies = false
    registerBaseTask = false
    featuresDir = "src/test/features"
    shardCoverageEnabled = true
    shardRunnersDir = "src/test/kotlin/bakery/ci/shards"
    shardRunnerPrefix = "CucumberShard"
    shardRunnerSuffix = "Runner.kt"
    shardRequiredExclusions = listOf("@personal")
    shardMinCount = 8
    shardBuildScript = "build.gradle.kts"
    shardCiWorkflow = "../.github/workflows/test.yml"
    shardCiContract = "../ci/run.sh"
    shardUnitWorkflowCommand = "ci/run.sh test"
    shardCiContractCommand = "./gradlew test"
    shardKtlintBaseline = "config/ktlint/baseline.xml"
    functionalShardCoverageEnabled = true
    functionalTestDir = "src/functionalTest/kotlin"
    functionalShardSelector = "build-include-tests"
    functionalExcludeSmokeTag = true
    functionalShardTaskPattern = "functionalTestShard[A-Z]"
    functionalShardMinCount = 6
}

hygieneConventions {
    actionsPinned {
        enabled = true
        rootDir = repositoryRoot
    }
    changelog {
        enabled = true
        file = "../CHANGELOG.md"
    }
    evals {
        enabled = true
    }
}

group = "education.cccp"
// MEM-CAT-3 (D3) — version propre dérivée du catalog workspace publié (pin unique settings).
// CNV-16 — JitPack derives the published version from the git tag (`-Pversion`);
// normal local/CI builds keep the catalog fallback. A JitPack build without the
// property is refused so the served artefact can never diverge from its tag.
val jitpackBuild = providers.environmentVariable("JITPACK").orNull == "true"
val versionProperty = providers.gradleProperty("version")
if (jitpackBuild && !versionProperty.isPresent) {
    error(
        "JitPack build requires -Pversion=\"\${VERSION#v}\" (see jitpack.yml). " +
            "Refusing to publish an artefact whose version does not match the git tag.",
    )
}
val catalogVersion =
    ws.versions.bakery.plugin
        .get()
version = versionProperty.getOrElse(catalogVersion)

dependencies {
    // BOM — workspace version alignment (workspace-bom, MEMPHIS)
    // MEM-CAT-3 (D5) — platform 0.0.100 : contraint document-plugin 0.0.24,
    // plantuml-plugin 0.0.10, codebase-plugin 0.0.18 sans hardcode.
    // GBL-014 — the Central BOM is a real platform; on JitPack the alignment
    // comes from the channel-projected catalogue (the JitPack BOM POM is not a
    // valid platform: no `dependencyManagement`, no module metadata).
    // Issue #5 — build-time only: publishing the platform pushed its
    // kotlin-stdlib 2.5.0 constraint onto the consumer's buildscript classpath.
    if (centralChannel) {
        compileOnly(platform("education.cccp:workspace-bom:$workspaceBomVersion"))
        testImplementation(platform("education.cccp:workspace-bom:$workspaceBomVersion"))
    }
    // Issue #5 — suppress the Kotlin plugin's default `kotlin-stdlib` publishing.
    compileOnly(kotlin("stdlib"))

    // kotlin-stdlib is pulled transitively (and pinned by the BOM). The
    // kotlin-stdlib-jdk8 shim is an empty artifact since Kotlin 1.8 and
    // pointless on JDK 25; it is no longer published versionless.

    api(libs.bundles.jbake)
    api(libs.bundles.jgit)
    api(libs.commons.io)
    implementation(libs.node.gradle)

    // Issue #5 — the published plugins still carry `kotlin-stdlib 2.5.0`; exclude
    // it so bakery consumers keep the Gradle-embedded Kotlin.
    implementation(ws.graphify.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    implementation(ws.codebase.contracts)
    implementation(ws.codebase.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    // GBL-014 — cross-borough N2/N0 artefacts are read from the channel-projected
    // `ws` catalogue: JitPack relabels them as `com.github.cccp-education...`,
    // Central keeps `education.cccp...`. Never a literal coordinate here.
    implementation(ws.api.key.pool.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    implementation(ws.i18n.contracts)
    // IMG-6 — bakery is the first consumer of the image plugin (shared provider
    // pool + normalisation); keep bakery's own scan/planner (D2).
    implementation(ws.image.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    // MEM-CAT-3 (D5) — document-plugin version comes from the `ws` catalogue.
    // PLT-DIAGRAM-OWNERSHIP US-5 (S-221) — CHE-DIAGRAM D1 (white diagrams):
    // document-plugin drags `org.w3c:epubcheck:5.2.1` which drags
    // `net.sf.saxon:Saxon-HE:11.4`. PlantUML serialises its SVG through the Saxon
    // on the bake classpath; 11.x emits `xmlns=''` (+ hex entities) on the root
    // child elements → the browser renders a uniform white box. bakery never runs
    // any EPUB validation (zero `epubcheck` reference in its source), so epubcheck
    // is excluded here: the bake falls back to a correct serializer.
    implementation(ws.document.plugin) {
        exclude(group = "org.w3c", module = "epubcheck")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }

    // PLT-DIAGRAM-OWNERSHIP US-4 (option A) — bakery builds the N0 PlantUML
    // translation port (`PlantumlTranslationPortAdapter` + `PlantumlSyntaxValidatorAdapter`)
    // and injects it into document. The plantuml borough owns the port
    // implementation; document only delegates (D1/D3).
    implementation(ws.plantuml.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    implementation(ws.plantuml.contracts)

    // LLM — LangChain4j + Ollama (BKY-IA-0)
    implementation(libs.langchain4j.ollama)

    // Coroutines — déjà en testImplementation via bundle,
    // on ajoute le core en implementation pour OllamaLlmService
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.jdk8)

    // Arrow-kt — functional programming (Either, Validation, Option, Raise DSL)
    implementation(libs.bundles.arrow)

    // RSS parsing — Rome (CS-8 remplace DocumentBuilderFactory DOM fragile)
    implementation(libs.rome)

    // Coroutines — IMPORTANT pour les tests asynchrones
    testImplementation(libs.bundles.coroutines)

    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.junit.platform.launcher)
    testImplementation(gradleTestKit())
    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.logback.classic)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.mockito.junit.jupiter)

    // Thymeleaf — rendering tests (BKY-JB-9 Phase A)
    testImplementation(libs.thymeleaf)

    // Cucumber dependencies
    testImplementation(libs.bundles.cucumber)
}

tasks.withType<Test> {
    forkEvery = 0
    // BKY-CI-ISOLATION — a 5-min default was exceeded by functionalTest under
    // parallel load (~4m50s alone), killing the task before results flushed.
    // Task-specific overrides below take precedence.
    timeout.set(Duration.ofMinutes(15))
    outputs.cacheIf { true }

    // BKY-CI-ISOLATION (V11) — pin JGit's default initial branch. The suite
    // creates bare remotes and clones them; JGit reads `init.defaultBranch`
    // from XDG_CONFIG_HOME/git/config (not GIT_CONFIG_GLOBAL). A dev box may
    // default to `main`, the CI runner to `master`, so the same test would be
    // green locally and red on CI. This tracked config makes it deterministic.
    environment(
        "XDG_CONFIG_HOME",
        layout.projectDirectory
            .dir("config/xdg")
            .asFile.absolutePath,
    )

    // BKY-CI-ISOLATION (V12) — pin the JVM timezone. `SiteContextCollector`
    // renders feed dates with `ZoneId.systemDefault()`; a `+0200` timestamp is
    // `2024-07-24` in Europe/Paris but `2024-07-23` under the runner's UTC.
    // A fixed zone keeps assertions deterministic across environments.
    systemProperty("user.timezone", "Europe/Paris")
}

// ────────────────────────────────────────────────────────────
// BKY-LANG-NAV-3 — Node.js host tests for the client-side switcher
// ────────────────────────────────────────────────────────────
// `lang-switch.js` is plain browser JS (no build step). Its pure resolver must
// replay the SAME shared vectors as the Kotlin host (decision D3), which only a
// JS runtime can prove. `node --test` runs the `.test.mjs` suite against both
// shipped copies of the module (maquette + publication), byte-identical.
node {
    download = true
    version = "26.13.1"
}

val nodeTest =
    tasks.register<Exec>("nodeTest") {
        description = "Runs Node.js tests for the client-side language switcher."
        group = "verification"

        inputs.dir("src/test/node")
        inputs.dir("src/main/resources/maquette/js")
        inputs.dir("src/main/resources/site/assets/js")
        inputs.file("src/main/resources/bakery/langswitch/lang-switch-path-vectors.json")
        outputs.dir(layout.buildDirectory.dir("node-test-results"))

        commandLine("node", "--test", "src/test/node/*.test.mjs")
        doLast {
            val resultsDir =
                layout.buildDirectory
                    .dir("node-test-results")
                    .get()
                    .asFile
            resultsDir.mkdirs()
            resultsDir.resolve("ok").writeText("ok")
        }
    }

// Specific configuration for plugin tests
// EPIC 11 — CucumberTestRunner excluded from unit tests: only cucumberTest task runs Cucumber
// This prevents double execution (~5min wasted). Cucumber tests are in bakery.scenarios package.
tasks.named<Test>("test") {
    classpath += files(tasks.named("jar"))
    classpath += files(tasks.named("pluginUnderTestMetadata"))

    systemProperty("gradle.plugin.repository", project.rootDir.resolve("build/libs").absolutePath)

    // BKY-CI-ISOLATION — forward the optional workspace-root override to the test
    // JVM. Absent (CI, fresh checkout) the guards resolve their local default and
    // skip when the real site is unreachable. Present, it proves the isolated-CI
    // behaviour locally: `./gradlew test -Dbakery.workspaceRoot=/nonexistent`.
    providers.systemProperty("bakery.workspaceRoot").orNull?.let {
        systemProperty("bakery.workspaceRoot", it)
    }

    // BKY-CI-ISOLATION (US-2c) — inject the *published* workspace catalog versions
    // resolved by Gradle. BakeryPluginPublicationTest must never read a neighbour
    // repository's working tree (racy between sessions, absent in isolated CI) —
    // patron graphify-gradle D5-RACE (S-029).
    systemProperty(
        "bakery.publishedCatalog.bakeryVersion",
        ws.versions.bakery.plugin
            .get(),
    )
    systemProperty(
        "bakery.publishedCatalog.bomVersion",
        ws.versions.workspace.bom
            .get(),
    )
    // CNV-16 — the platform value is no longer derivable from the JitPack
    // catalog (its BOM POM is not a platform); it is injected so the guard can
    // still detect any drift with the `gradle.properties` single source.
    systemProperty(
        "bakery.publishedCatalog.platformBomVersion",
        workspaceBomVersion,
    )

    // BKY-PLT-3 — inject the resolved Saxon coordinates of the bake and functional
    // classpaths. SaxonToolchainGuardTest fails `check` if the faulty 11.x branch
    // returns (document-plugin -> epubcheck -> Saxon-HE:11.4 serialises SVG with
    // `xmlns=''`; BKY-PLANTUML-D1). Resolution is deferred to execution time so
    // configuration stays cheap; the test never resolves a configuration itself.
    doFirst {
        fun saxonOf(configurationName: String): String =
            project.configurations
                .getByName(configurationName)
                .resolvedConfiguration
                .resolvedArtifacts
                .filter { it.moduleVersion.id.group == "net.sf.saxon" }
                .joinToString("\n") {
                    "${it.moduleVersion.id.group}:${it.moduleVersion.id.name}:${it.moduleVersion.id.version}"
                }

        systemProperty("bakery.saxon.runtimeClasspath", saxonOf("runtimeClasspath"))
        systemProperty("bakery.saxon.functionalTestRuntimeClasspath", saxonOf("functionalTestRuntimeClasspath"))
    }

    useJUnitPlatform { excludeEngines("cucumber") }

    // Exclude Cucumber step definitions and runners from unit test discovery.
    // bakery.scenarios.CucumberTestRunner et contracts.pipeline.scenarios.CucumberTestRunner
    // sont des @Suite @IncludeEngines("cucumber") ; sans l'engine cucumber (exclu ci-dessus),
    // ces runners restent bloqués indéfiniment et empêchent :test de terminer.
    filter {
        excludeTestsMatching("bakery.scenarios.*")
        excludeTestsMatching("contracts.pipeline.scenarios.*")
        // CI shards are a CI-only concern (run by their own tasks); keep them out
        // of the unit `test` discovery so a @Suite class never hangs here.
        excludeTestsMatching("bakery.ci.shards.*")
    }

    maxParallelForks = 2
}

// 0. XB-FP-7 (S-322) — fixtures shared by unit/BDD and functional/TestKit.
// Before this source set, every BDD shard compiled the whole `functionalTest`
// tree (30 files, ~7 100 lines) just for `FuncTestsConstants` and
// `createConfigFile`.
val sharedTest: SourceSet by sourceSets.creating {
    java { srcDirs("src/sharedTest/kotlin") }
}

// 1. The functionalTest source set is created by the smoke convention (which
// applies `education.cccp.build.functional-test`); retrieve it to keep the
// custom classpath (sharedTest, main output) and dependencies.
val functionalTest: SourceSet = sourceSets.getByName("functionalTest")

// 2. Keep the explicit functionalTest dependencies (TestKit, JUnit, AssertJ,
// coroutines, jgit) plus the sharedTest and main outputs on the classpath.
dependencies {
    // GBL-014 — Central BOM platform only on the `central` channel (see main deps).
    if (centralChannel) {
        add(functionalTest.implementationConfigurationName, platform("education.cccp:workspace-bom:$workspaceBomVersion"))
    }

    add(functionalTest.implementationConfigurationName, gradleTestKit())
    add(functionalTest.implementationConfigurationName, kotlin("test-junit5"))

    // Ajouter les dépendances nécessaires explicitement
    add(functionalTest.implementationConfigurationName, libs.slf4j.api)
    add(functionalTest.runtimeOnlyConfigurationName, libs.logback.classic)
    add(functionalTest.runtimeOnlyConfigurationName, libs.junit.platform.launcher)

    // CORRECTION: Ajouter AssertJ pour les assertions
    add(functionalTest.implementationConfigurationName, libs.assertj.core)

    // Ajouter Mockito si nécessaire
    add(functionalTest.implementationConfigurationName, libs.mockito.kotlin)
    add(functionalTest.implementationConfigurationName, libs.mockito.junit.jupiter)

    libs.bundles.coroutines
        .get()
        .forEach { add(functionalTest.implementationConfigurationName, it) }

    libs.bundles.jgit
        .get()
        .forEach { add(functionalTest.implementationConfigurationName, it) }

    // XB-FP-7 (S-322) — shared fixtures compiled once for both suites.
    if (centralChannel) {
        add(sharedTest.implementationConfigurationName, platform("education.cccp:workspace-bom:$workspaceBomVersion"))
    }
    add(sharedTest.implementationConfigurationName, kotlin("stdlib"))
    add(sharedTest.implementationConfigurationName, libs.assertj.core)
    add(functionalTest.implementationConfigurationName, sharedTest.output)
    // BKY-NETLIFY — functional tests assert the payload digest the plugin will
    // compute (same pure object), so the main output is on the test classpath.
    add(functionalTest.implementationConfigurationName, sourceSets.main.get().output)
}

// 3. Functional test task — registered by the `functional-test` convention
// (applied by `smoke`), configured here with the custom classpath.
tasks.withType<Test>().matching { it.name == "functionalTest" }.configureEach {
    description = "Runs functional tests."
    group = "verification"
    testClassesDirs = functionalTest.output.classesDirs
    classpath = configurations[functionalTest.runtimeClasspathConfigurationName] + functionalTest.output + sharedTest.output

    failOnNoDiscoveredTests = false

    systemProperty("test.timeout.multiplier", "2")

    maxParallelForks = 3
}

// CORRECTION: Gérer les duplications de ressources pour functionalTest
tasks.named<ProcessResources>(functionalTest.processResourcesTaskName) { duplicatesStrategy = EXCLUDE }

// ────────────────────────────────────────────────────────────
// E2E Test SourceSet + Playwright (BKY-JB-9 Phase B)
// ────────────────────────────────────────────────────────────

// 1. Créer le SourceSet e2eTest
val e2eTest: SourceSet by sourceSets.creating {
    java { srcDirs("src/e2eTest/kotlin") }
    resources { srcDirs("src/e2eTest/resources") }
}

// 2. Dépendances e2eTest : Playwright + JUnit5 + AssertJ + full test runtime
dependencies {
    // GBL-014 — Central BOM platform only on the `central` channel (see main deps).
    if (centralChannel) {
        add(e2eTest.implementationConfigurationName, platform("education.cccp:workspace-bom:$workspaceBomVersion"))
    }

    add(e2eTest.implementationConfigurationName, sourceSets.main.get().output)
    add(e2eTest.implementationConfigurationName, sourceSets.test.get().output)
    add(e2eTest.implementationConfigurationName, libs.playwright)
    add(e2eTest.implementationConfigurationName, kotlin("test-junit5"))
    add(e2eTest.implementationConfigurationName, libs.assertj.core)
    add(e2eTest.implementationConfigurationName, libs.thymeleaf)
    add(e2eTest.implementationConfigurationName, libs.bundles.jbake)
    add(e2eTest.implementationConfigurationName, libs.bundles.jgit)
    add(e2eTest.implementationConfigurationName, libs.commons.io)
    add(e2eTest.implementationConfigurationName, libs.bundles.cucumber)
    add(e2eTest.implementationConfigurationName, libs.langchain4j.ollama)
    add(e2eTest.implementationConfigurationName, libs.node.gradle)
    add(e2eTest.implementationConfigurationName, ws.graphify.plugin)
    add(e2eTest.implementationConfigurationName, ws.codebase.contracts)
    add(e2eTest.implementationConfigurationName, libs.bundles.coroutines)
    add(e2eTest.implementationConfigurationName, libs.kotlinx.coroutines.test)
    add(e2eTest.implementationConfigurationName, libs.slf4j.api)
    add(e2eTest.implementationConfigurationName, libs.mockito.kotlin)
    add(e2eTest.implementationConfigurationName, libs.mockito.junit.jupiter)
    add(e2eTest.runtimeOnlyConfigurationName, libs.logback.classic)
    add(e2eTest.runtimeOnlyConfigurationName, libs.junit.platform.launcher)
}

// Issue #5 — the kotlin-stdlib-jdk7/jdk8 shims are empty since Kotlin 1.8 and
// must not leak into the E2E runtime classpath (transitive cross-borough deps).
configurations[e2eTest.implementationConfigurationName].apply {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
}

// 3. Tâche e2eTest — Playwright browser tests (séparés de check)
val e2eTestTask =
    tasks.register<Test>("e2eTest") {
        description = "Runs E2E tests with Playwright browser."
        group = "verification"
        testClassesDirs = e2eTest.output.classesDirs
        classpath = configurations[e2eTest.runtimeClasspathConfigurationName] + e2eTest.output

        failOnNoDiscoveredTests = false

        // Les tests E2E nécessitent Chromium installé.
        // La tâche installPlaywright (NpxTask) gère l'installation automatiquement.
        dependsOn("installPlaywright")

        maxParallelForks = 1

        timeout.set(Duration.ofMinutes(10))
    }

// 4. Tâche installPlaywright — installe Chromium via le plugin Gradle Node
// Utilise NpxTask au lieu d'un appel manuel en ligne de commande.
// Cache persistant : skip si Chromium déjà présent dans ~/.cache/ms-playwright/

tasks.register<NpxTask>("installPlaywright") {
    group = "verification"
    description = "Install Playwright Chromium browser for E2E tests."
    command.set("playwright")
    args.addAll("install", "chromium")
    onlyIf {
        val cache = file("${System.getProperty("user.home")}/.cache/ms-playwright")
        // A directory prefix is not a browser: a Chromium built for another distro
        // (runner image migration) or a half-extracted cache leaves the dir but
        // no runnable binary, and Playwright then fails with "Failed to install
        // browsers". Require the executable itself (S-264).
        cache.listFiles()?.none { dir ->
            dir.name.startsWith("chromium-") && dir.resolve("chrome-linux/chrome").canExecute()
        } ?: true
    }
}

// 5. Gérer les duplications de ressources pour e2eTest
tasks.named<ProcessResources>(e2eTest.processResourcesTaskName) {
    duplicatesStrategy = EXCLUDE
}

// NOTE : e2eTest n'est PAS dans tasks.check{} — il doit être lancé explicitement
// via ./gradlew e2eTest. Playwright + Chromium sont installés automatiquement
// via la tâche installPlaywright (NpxTask, plugin Gradle Node).

// 4. Configurer les sources sets pour Cucumber (test standard)
sourceSets {
    test {
        resources { srcDir("src/test/features") }
        // Steps dans scenarios/
        java { srcDir("src/test/scenarios") }
    }
}

// 5. The `functional-test` convention makes functionalTest inherit from
// testImplementation (JUnit/TestKit/AssertJ); custom dependencies stay above.

// 6. Add the compiled sharedTest classes to the test classpath.
dependencies { testImplementation(sharedTest.output) }

configurations {
    // Exclure logback-classic du classpath de test
    named("testRuntimeClasspath") { exclude(group = "ch.qos.logback", module = "logback-classic") }
    named("testImplementation") { exclude(group = "ch.qos.logback", module = "logback-classic") }
    // Exclure logback-classic du classpath de functionalTest
    named(functionalTest.runtimeClasspathConfigurationName) {
        exclude(group = "ch.qos.logback", module = "logback-classic")
    }
}

// SS-8c / T-DATA-ONLY — the POS-mode site guards, business domain and BDD
// moved from the site build into bakery (`bakery.pos.*`). Their acceptance
// needs the site tree, so they live in a dedicated source set outside `check`;
// the site workflow runs `-PsiteProjectDir=<site> posTest`.
val posTest: SourceSet by sourceSets.creating
tasks.named<ProcessResources>(posTest.processResourcesTaskName) {
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
}

configurations.named(posTest.implementationConfigurationName) {
    extendsFrom(configurations.implementation.get(), configurations.testImplementation.get())
}

// The POS-mode BDD/FT bake with jbake-core 2.7.0, compiled against AsciidoctorJ
// 2.5.7. The main classpath drags AsciidoctorJ 3.x (document-plugin), whose
// `AttributesBuilder.attributes(String[])` was removed; force the vintage API.
configurations.named(posTest.runtimeClasspathConfigurationName) {
    resolutionStrategy.force("org.asciidoctor:asciidoctorj:2.5.7")
}

dependencies {
    add(posTest.implementationConfigurationName, sourceSets.main.get().output)
    add(
        posTest.implementationConfigurationName,
        "io.cucumber:cucumber-java8:${libs.versions.cucumber.get()}",
    )
    // The POS-mode BDD/FT bake the real tree with JBake's Oven (bakery itself uses
    // the Gradle JBakeTask, so jbake-core is not on the main classpath).
    add(
        posTest.implementationConfigurationName,
        "org.jbake:jbake-core:2.7.0",
    )
}

val posTestTask =
    tasks.register<Test>("posTest") {
        group = "verification"
        description = "Runs the POS-mode site guards, business tests and BDD (needs -PsiteProjectDir)."
        testClassesDirs = posTest.output.classesDirs
        classpath = posTest.runtimeClasspath
        systemProperty("site.projectDir", providers.gradleProperty("siteProjectDir").getOrElse(""))
        filter {
            // The fixture BDD runner is the office-independent proof; keep the
            // talaria instance suite unchanged.
            excludeTestsMatching("bakery.pos.PosFixtureCucumberRunner")
        }
        testLogging {
            events("passed", "skipped", "failed")
            exceptionFormat = FULL
        }
    }

// GBL-025 — CI proof that does not depend on the private `office` tree: the
// published `site-pos` resource is the fixture. Proves the fail-closed POS
// contract, the pure business domain and the non-deployment BDD. The
// site-dependent deploy guards stay in `posTest` (talaria workflow).
val sitePosFixture = layout.projectDirectory.dir("src/main/resources/site-pos").asFile
tasks.register<Test>("posFixtureTest") {
    group = "verification"
    description = "POS contract, business and guard units against the data-free site-pos fixture."
    testClassesDirs = posTest.output.classesDirs
    classpath = posTest.runtimeClasspath
    useJUnitPlatform {
        // The `site` tag marks assertions bound to the private talaria tree.
        // They stay in `posTest`; the fixture proof runs everything else.
        excludeTags("site")
    }
    systemProperty("site.projectDir", sitePosFixture.absolutePath)
    filter {
        // The talaria BDD runner and the deploy guards build their fixtures from
        // the private site tree; only the fixture runner and the business/domain
        // proofs are office-independent.
        excludeTestsMatching("bakery.pos.PosCucumberRunner")
        excludeTestsMatching("bakery.pos.deploy.*")
    }
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = FULL
    }
}

// 7. Tâche dédiée aux tests Cucumber
val cucumberTest =
    tasks.register<Test>("cucumberTest") {
        description = "Runs Cucumber BDD tests"
        group = "verification"

        testClassesDirs =
            sourceSets.test
                .get()
                .output.classesDirs

        classpath = configurations.testRuntimeClasspath.get() +
            sourceSets.test.get().output +
            sourceSets.main.get().output +
            files(tasks.jar.get().archiveFile) +
            files(tasks.named("pluginUnderTestMetadata"))

        dependsOn(tasks.classes)

        useJUnitPlatform {
            excludeEngines("junit-jupiter")
        }

        // CI shards are run by their own dedicated tasks (`.github/workflows/test.yml`);
        // exclude them from the local aggregate discovery to avoid double execution.
        filter {
            excludeTestsMatching("bakery.ci.shards.*")
        }

        systemProperty("cucumber.junit-platform.naming-strategy", "long")
        systemProperty("org.gradle.daemon", "false")

        testLogging {
            events("passed", "skipped", "failed")
            showStandardStreams = false
            exceptionFormat = FULL
        }

        dependsOn(tasks.classes)

        maxParallelForks = 1
        forkEvery = 0

        // BKY-CI-ISOLATION — the suite runs ~6 min; the former 5-min timeout was
        // exceeded at the wire, killing the task before results flushed (flaky,
        // non-deterministic failure counts). Raised to a safe margin.
        timeout.set(Duration.ofMinutes(15))

        doLast {
            val tempDir = File(System.getProperty("java.io.tmpdir"))
            val oneHourAgo = System.currentTimeMillis() - (60 * 60 * 1000)

            tempDir
                .listFiles { file ->
                    file.isDirectory &&
                        file.name.startsWith("gradle-test-") &&
                        file.lastModified() < oneHourAgo
                }?.forEach { oldDir ->
                    try {
                        if (oldDir.deleteRecursively()) println("  Cleaned: ${oldDir.name}")
                    } catch (_: Exception) {
                    }
                }
        }
    }

// ────────────────────────────────────────────────────────────
// CI shards — parallel `.github/workflows/test.yml`
// ────────────────────────────────────────────────────────────
// The monolithic `cucumberTest` (all 71 features) and `functionalTest` (23
// classes) are split in CI into exhaustive, disjoint shards, each on its own
// runner machine. Exhaustiveness/disjointness are guarded by
// `bakery.ci.BakeryCucumberShardCoverageTest`.
//
// Local = Build (tests = CI): the shards execute only when `CI` is set, so the
// local `check` shape is unchanged. Kover pulls every instrumented `Test` task,
// but a skipped shard has no binary report and kover tolerates its absence.
data class CucumberTaskSpec(
    val taskName: String,
    val description: String,
    val runnerClass: String,
)

fun registerCucumberTask(spec: CucumberTaskSpec): TaskProvider<Test> =
    tasks.register<Test>(spec.taskName) {
        description = spec.description
        group = "verification"

        testClassesDirs =
            sourceSets.test
                .get()
                .output.classesDirs
        classpath =
            configurations.testRuntimeClasspath.get() +
            sourceSets.test.get().output +
            sourceSets.main.get().output +
            files(tasks.jar.get().archiveFile) +
            files(tasks.named("pluginUnderTestMetadata"))

        dependsOn(tasks.classes)

        useJUnitPlatform { excludeEngines("junit-jupiter") }

        systemProperty("cucumber.junit-platform.naming-strategy", "long")
        systemProperty("org.gradle.daemon", "false")

        testLogging {
            events("passed", "skipped", "failed")
            showStandardStreams = false
            exceptionFormat = FULL
        }

        maxParallelForks = 1
        forkEvery = 0
        timeout.set(Duration.ofMinutes(15))

        onlyIf { System.getenv("CI") != null }

        filter { includeTestsMatching(spec.runnerClass) }
    }

val cucumberShardSpecs =
    listOf(
        CucumberTaskSpec(
            "cucumberTestShardJbakeCoreFoundations",
            "CI shard — jbake core foundations (minimal config, site tasks, contact, scaffolding, IA config)",
            "bakery.ci.shards.CucumberShardJbakeCoreFoundationsRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardJbakeCoreComponents",
            "CI shard — jbake core components (article, thymeleaf, google forms, firebase, layouts, theme)",
            "bakery.ci.shards.CucumberShardJbakeCoreComponentsRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardJbakeCorePipelines",
            "CI shard — jbake core pipelines (e2e, article, lens, config cascade, i18n deploy)",
            "bakery.ci.shards.CucumberShardJbakeCorePipelinesRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardLensTree",
            "CI shard — augmented context, config resolution, accessibility, analytics, article template",
            "bakery.ci.shards.CucumberShardLensTreeRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardSiteTree",
            "CI shard — pivot YAML and site tree (node, traversal, content, YAML, theme, i18n subtree, scaffold)",
            "bakery.ci.shards.CucumberShardSiteTreeRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardLangSwitchCore",
            "CI shard — language switch core (switch, i18n migration, page assets, tree bake, URL resolver)",
            "bakery.ci.shards.CucumberShardLangSwitchCoreRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardLangSwitchEcosystem",
            "CI shard — language switch ecosystem (RTL, SEO, contact security, variant bake, template tree, DNS)",
            "bakery.ci.shards.CucumberShardLangSwitchEcosystemRunner",
        ),
        CucumberTaskSpec(
            "cucumberTestShardI18nMassPipeline",
            "CI shard — i18n mass/client/template, config mapping, N0 pipeline-contracts",
            "bakery.ci.shards.CucumberShardI18nMassPipelineRunner",
        ),
    )

val cucumberShardTasks = cucumberShardSpecs.map { registerCucumberTask(it) }

tasks.register("cucumberShards") {
    description = "Runs every CI BDD shard (exhaustive, disjoint parallel partition)."
    group = "verification"
    dependsOn(cucumberShardTasks)
}

// ── functionalTest shards (6, S-259) ──────────────────────────
// Same shape as `functionalTest`, narrowed by class. The partition is guarded
// by `bakery.ci.BakeryCucumberShardCoverageTest` (every @Test class exactly once).
fun registerFunctionalShard(
    taskName: String,
    shardDescription: String,
    configureFilter: Action<TestFilter>,
): TaskProvider<Test> =
    tasks.register<Test>(taskName) {
        description = shardDescription
        group = "verification"

        testClassesDirs = functionalTest.output.classesDirs
        classpath = configurations[functionalTest.runtimeClasspathConfigurationName] + functionalTest.output + sharedTest.output

        failOnNoDiscoveredTests = false

        systemProperty("test.timeout.multiplier", "2")
        maxParallelForks = 3
        onlyIf { System.getenv("CI") != null }

        filter(configureFilter)
    }

// S-259 — rebalanced to 6 shards (A–F). The previous 3-shard split left the
// critical-path shard at ~4 m 30 s (its per-class test wall ≈ the sum of the
// class spans: this suite's GradleTestKit nested builds barely parallelise, so
// the shard wall tracks the work *sum*, not the work / forks). Six shards of
// ≈ 50-67 s of span each flatten `max(shard)` well under the BDD critical path.
// Balanced by measured per-class wall (S-258 CI run `38765960426`).
val functionalTestShardA =
    registerFunctionalShard(
        "functionalTestShardA",
        "Runs functional tests — shard A (bake variants, i18n content).",
    ) {
        includeTestsMatching("bakery.BakeVariantsFunctionalTest")
        includeTestsMatching("bakery.ContentI18nExcludePathsFunctionalTest")
        includeTestsMatching("bakery.ContentI18nParallelismFunctionalTest")
        includeTestsMatching("bakery.I18nDeployTaskOrderingFunctionalTest")
        includeTestsMatching("bakery.TranslateI18nClientFunctionalTest")
        includeTestsMatching("bakery.ContactSecFixtureFunctionalTest")
        includeTestsMatching("bakery.LangSwitchScaffoldFunctionalTest")
    }

val functionalTestShardB =
    registerFunctionalShard(
        "functionalTestShardB",
        "Runs functional tests — shard B (scaffolding, tree bake, config mapping, ollama pool).",
    ) {
        includeTestsMatching("bakery.ScaffoldFunctionalTests")
        includeTestsMatching("bakery.ScaffoldBakeFunctionalTest")
        includeTestsMatching("bakery.TreeBakeFunctionalTest")
        includeTestsMatching("bakery.VerifyConfigurationMappingFunctionalTest")
        includeTestsMatching("bakery.SiteOllamaActivatesTranslationPoolFunctionalTest")
        includeTestsMatching("bakery.site.structure.SiteStructureTasksFunctionalTest")
        includeTestsMatching("bakery.site.structure.SiteStructureFixtureFunctionalTest")
        includeTestsMatching("bakery.site.structure.SiteStructureGenerateFunctionalTest")
        includeTestsMatching("bakery.site.appearance.AppearanceTasksFunctionalTest")
        includeTestsMatching("bakery.i18n.repair.VariantMaintenanceTasksFunctionalTest")
        includeTestsMatching("bakery.i18n.variant.reopen.VariantReopenTasksFunctionalTest")
        includeTestsMatching("bakery.i18n.variant.VariantConvergenceReportFunctionalTest")
    }

val functionalTestShardC =
    registerFunctionalShard(
        "functionalTestShardC",
        "Runs functional tests — shard C (plugin contract, integration, assets, dogfooding dry-run).",
    ) {
        includeTestsMatching("bakery.BakeryPluginFunctionalTests")
        includeTestsMatching("bakery.ArchitectureValidationTest")
        includeTestsMatching("bakery.ValidateFirebaseConfigFunctionalTests")
        includeTestsMatching("bakery.PageAssetsFunctionalTest")
        includeTestsMatching("bakery.CherolivComDogfoodingDryRunFunctionalTest")
    }

val functionalTestShardD =
    registerFunctionalShard(
        "functionalTestShardD",
        "Runs functional tests — shard D (template materialization, profile publisher, seo, i18n deploy smoke).",
    ) {
        includeTestsMatching("bakery.MaterializeTemplatesFunctionalTest")
        includeTestsMatching("bakery.ProfilePublisherFunctionalTest")
        includeTestsMatching("bakery.InjectSeoFunctionalTest")
        includeTestsMatching("bakery.LocalizeSeoHeadFunctionalTest")
        includeTestsMatching("bakery.MigrateContentI18nDeploySmokeFunctionalTest")
        includeTestsMatching("bakery.CiMirrorFunctionalTest")
    }

val functionalTestShardE =
    registerFunctionalShard(
        "functionalTestShardE",
        "Runs functional tests — shard E (dns, netlify, contact security, lang switch injection).",
    ) {
        includeTestsMatching("bakery.ScaffoldContactSecFunctionalTest")
        includeTestsMatching("bakery.ProvisionDnsFunctionalTest")
        includeTestsMatching("bakery.NetlifyFunctionalTest")
        includeTestsMatching("bakery.InjectLangSwitchFunctionalTest")
        includeTestsMatching("bakery.GenerateArticleImagesFunctionalTest")
    }

val functionalTestShardF =
    registerFunctionalShard(
        "functionalTestShardF",
        "Runs functional tests — shard F (pivot YAML, translation, rtl, contact fixture, scaffold).",
    ) {
        includeTestsMatching("bakery.GeneratePivotYamlFunctionalTest")
        includeTestsMatching("bakery.IntegrationRestoredFunctionalTests")
        includeTestsMatching("bakery.TranslateTemplatesFunctionalTest")
        includeTestsMatching("bakery.InjectRtlDirectionFunctionalTest")
        includeTestsMatching("bakery.TranslateI18nClientOllamaConfigFunctionalTest")
    }

tasks.register("functionalShards") {
    description = "Runs every functionalTest shard (exhaustive, disjoint parallel partition)."
    group = "verification"
    dependsOn(
        functionalTestShardA,
        functionalTestShardB,
        functionalTestShardC,
        functionalTestShardD,
        functionalTestShardE,
        functionalTestShardF,
    )
}

tasks.check {
    dependsOn(cucumberTest)
    dependsOn(nodeTest)
}

koverConventions {
    enabled = true
    threshold = 85.0
}

// SS-8c — the talaria site-specific code (`bakery.pos.*`) is exercised by the
// dedicated `posTest` source set (run by the site workflow with the site
// tree, not by bakery `check`). Exclude it from bakery's coverage threshold so the
// generic plugin still proves its own 85 % and the POS-mode proof stays explicit.
plugins.withId("org.jetbrains.kotlinx.kover") {
    kover {
        currentProject {
            instrumentation {
                // GBL-019 US-6 — kover aggregates every Test task into its total
                // report, which would drag `smokeTest` back into `check` (the smoke
                // convention forbids it).
                disabledForTestTasks.add("smokeTest")
            }
        }
        reports {
            filters {
                excludes {
                    // The POS mode is proven by the dedicated `posTest` run against
                    // a real site tree; it is not part of bakery's own coverage.
                    classes("bakery.pos.*")
                    // GBL-019 — the smoke test class is excluded from functionalTest
                    // and runs only via the non-instrumented `smokeTest` task.
                    classes("bakery.smoke.*")
                }
            }
        }
    }
}

// GBL-019 US-6 — the deliverable is a *usable* baked site (N pages, zero dead
// internal link, target article readable, OG image present, injected draft
// defect excluded), proven by the @Tag("smoke") BakerySmokeTest. Declaring the
// deliverable enables `verifySmokeCoverage` on `check`; `smokeTest` stays out
// of `check`.
smoke {
    deliverable = "site"
}

gradlePlugin {
    plugins {
        create("bakery") {
            id =
                libs.plugins.bakery
                    .get()
                    .pluginId
            implementationClass = "bakery.BakeryPlugin"
            displayName = "Bakery Plugin"
            description = "Gradle plugin for static site generation."
            tags.set(listOf("jbake", "static-site-generator", "blog", "jgit", "asciidoc", "markdown", "thymeleaf"))
        }
    }
    website = "https://cccp-education.github.io/"
    vcsUrl = "https://github.com/cccp-education/bakery-gradle.git"
    testSourceSets(functionalTest)
}

publishingConventions {
    publicationType = "PLUGIN"
    pomName = gradlePlugin.plugins.getByName("bakery").displayName
    pomDescription = gradlePlugin.plugins.getByName("bakery").description
    // CNV-21-3 / CNV-20 — published-pin guard from conventions 0.0.56; the
    // expected version is injected from the published workspace catalogue.
    publishedPinArtifact = "bakery-plugin"
    publishedPinExpectedVersion = catalogVersion
    publishedPinPluginId = "education.cccp.bakery"
}

publishing {
    repositories {
        mavenCentral()
    }
}
