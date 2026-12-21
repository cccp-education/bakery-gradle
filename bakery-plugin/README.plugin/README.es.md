<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Guía del Plugin

> Guía del runner de tareas e internos del plugin Gradle `bakery-plugin` — cada tarea, su configuración, los canales de publicación y la organización de módulos. Para la configuración del build script y el ejemplo YAML consumidor, ver el [README raíz](../../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Cobertura](https://img.shields.io/static/v1?label=cobertura&message=%E2%89%A585%25&color=green)]()
[![Licencia](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licencia)](../LICENCE)

- **Versión**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **Publicación**: Maven Central (nmcp) **y** Gradle Plugin Portal (`publishPlugins`) — mismo commit, tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Gate de cobertura**: `koverThresholdCheck` (≥ 85 %)

🌐 Idiomas: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | **Español** | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## Aplicar el plugin

```kotlin
plugins {
    id("education.cccp.bakery") version "0.0.85"
}

bakery {
    configPath = file("site.yml").absolutePath
    ia {
        baseUrl = "http://localhost:11434"
        modelName = "gpt-oss:120b-cloud"
    }
}
```

Con un `configPath` válido se registra el pipeline completo; sin él (o si el archivo
falta/es inválido) el plugin entra en **modo scaffold-only** (`generateSite`,
`generateSiteFromIntention`, `deployProfile`). Las tareas de estructura, apariencia,
verificación del bake y mantenimiento de variantes se registran **incondicionalmente**:
nunca exigen `site.yml`, el sitio aporta sus datos.

Línea de comandos: `./gradlew <tarea>` — añadir `-P<propiedad>=<valor>` para las
propiedades listadas en cada sección. Se respeta `gradle.properties` para
`bakery.config.path=site.yml`.

## Consumo mediante runner-gradle (N3)

[`runner-gradle`](../../../runner-gradle) es el orquestador ligero del workspace (N3) que
aplica el plugin publicado y lo apunta a un sitio cada vez. Un repositorio de sitio es
**data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — no lleva build Gradle
propio. El runner resuelve el plugin mediante el catálogo workspace publicado
(`ws.plugins.bakery`) y cablea la configuración del sitio indicado por `-PsiteName`:

- `-PsiteName=<domain>` (obligatorio) — selecciona el sitio; la ruta de config pasa a ser
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` por defecto `~/workspace/office`).
- `-Pchannel=central|jitpack` — canal de publicación usado para la resolución
  catálogo/plugin (por defecto `central`).
- Toda propiedad bakery `-P` pasa tal cual (`-Pstructure=…`, `-PsiteStructureRoot=…`,
  `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …).
- Reenvío LLM opt-in: `-PllmSingleEndpoint=<url>` (con `-PllmModel=<name>`) fija un
  endpoint `ia { }` explícito, `-PllmPlantumlModel=<name>` enruta el modelo de diagramas y
  `-PiaParseRepairEnabled=true` activa la reparación de parseo asistida.

Desde `runner-gradle/`:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

El runner fija el catálogo/BOM workspace para que cada sitio horneado mediante N3 resuelva
el mismo plugin publicado y el mismo conjunto de dependencias. Un build consumidor directo
(el ejemplo del [README raíz](../../README.md)) aplica el plugin por sí mismo; ambos caminos
ejercen las mismas tareas y el mismo contrato `site.yml` / `site.model.yml`.

## Catálogo de tareas

### Ciclo de vida y entrega

| Tarea | Grupo | Qué hace |
|-------|-------|----------|
| `bake` | — | Render de referencia JBake |
| `bakeVariants` | transform | Hornea cada variante `i18n/{lang}/` desplegable con el motor compatible con diagramas |
| `pagefind` | transform | Indexa el árbol horneado con Pagefind (por idioma) |
| `validateSearchIndex` | validate | Guarda: un índice no vacío por idioma escenificado |
| `serve` | info | Servidor estático del árbol horneado (referencia + variantes). `-PservePort` (por defecto `8820`) |
| `publishSite` | publish | Agregado: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | Push JGit del árbol horneado / maqueta / archivos de perfil |
| `pushCiMirror` | deploy | Publica la fuente del sitio + overlay espejo CI (`pushCiMirror`) |
| `deployNetlify` | deploy | Despliegue por subida directa a Netlify (digest-aware, `dryRun` disponible) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | Todos los objetivos configurados (Pages + Netlify) |
| `generateNetlifyToml` | deploy | Escribe `netlify.toml`, `_headers`, `_redirects` (salida opt-in únicamente) |
| `provisionDns` | deploy | Reconcilia registros DNS OVH frente a la sección `dns:` (dry-run por defecto) |

### Estructuras de sitio y verificación data-only

| Tarea | Grupo | Contrato y configuración |
|-------|-------|--------------------------|
| `generateSite` | generate | Scaffold determinista. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | Deriva un `site.model.yml` desde rutas y `jbake.properties` (nunca cuerpos ni `site.yml`) |
| `verifySiteStructure` | — | Guarda del contrato de estructura. `-PsiteStructureRoot` (`.`), `-PsiteStructureModel` (`<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | Ejecuta las pasadas de apariencia declaradas en `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | verification | Manifiesto golden estructural y guarda de deriva. `-PbakeDir` (`build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | Verifica variantes horneadas y diagramas. `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | Audita el artefacto desplegado frente a `deployment:`. `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### Contenido e i18n

| Tarea | Grupo | Qué hace |
|-------|-------|----------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | Scaffold, artículo y tema asistidos por LLM desde las intenciones del DSL |
| `generateArticleImages` | generate | Tarjetas de artículo / `og:image` desde la cadena de providers (opt-in, cache por manifiesto) |
| `migrateToI18n` | transform | Migra plantillas a `i18n/{lang}/`, extrae mensajes (`i18nMigration {}`) |
| `migrateContentI18n` | transform | Traducción delta de artículos vía `document-gradle` (`contentI18nMigration {}`), block-aware, retry de bloques `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | Localiza plantillas; materializa un árbol desplegable desde un bundle congelado (cero LLM) |
| `translateI18nClient` | transform | Traducción delta de diccionarios JS (`i18nClient {}`), catálogos anidados soportados |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Selector de idioma same-page, chrome SEO, `<head>` localizado por variante |
| `injectRtlDirection` | transform | Añade `:jbake-lang:` y dirección RTL (`ar`, `ur`, `fa`) a artículos traducidos |
| `scaffoldContactSec` | transform | Scaffold endurecido del formulario de contacto (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | Convierte un archivo AsciiDoc a pivote YAML (separación estructura/contenido) |

Guarda de calidad de respuestas LLM: un rechazo o una fuga de razonamiento es un fallo
de traducción, nunca un archivo escrito (`LlmResponseQuality`). Opciones `ia {}`:
`baseUrl`, `modelName`, `timeout`, `enabled`, `plantumlModelName`
(modelo dedicado a diagramas), `parseRepairEnabled` (reparación de parseo asistida opt-in).

### Mantenimiento y reapertura de variantes (determinista, sin LLM)

| Par de tareas | Predicado |
|---------------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | Frontmatter estructural, etiqueta PlantUML, macro toc, opciones de tabla, centinelas LLM |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | Fuga de referencia / centinela modelo en artículos **y** plantillas |
| `scanFrozenProse` / `reopenFrozenProse` | Prosa de referencia aún verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | Salto de línea bruto en una etiqueta PlantUML entrecomillada (retry quirúrgico del bloque) |
| `scanRefusals` / `reopenRefusals` | Rechazo LLM (a nivel de bloque cuando la estructura alinea) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | Diagrama aún en el idioma de referencia; artículos divergentes neutralizados |
| `reportConvergence` | Informe de convergencia por idioma (`build/bakery/convergence-report.adoc`) |

Configuración: `-PvariantBakeRoot` (`jbake`), `-PvariantLanguages` (CSV, por defecto:
cada variante), `-PreferenceLanguage` (`fr`), `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`), `-PconvergenceSiteName`. Los informes van a
`build/bakery/*.txt`; cada escritura es delta-only (ley de economía de tinta). Una
etiqueta `toc-title` faltante falla con un mensaje accionable.

### Auditorías y validación

| Tarea | Grupo | Qué hace |
|-------|-------|----------|
| `accessibilityAudit` | audit | Auditoría WCAG/RGAA del sitio horneado (JSON/ASCII) — DSL `a11y {}` |
| `validateFirebaseConfig` | validate | Coherencia de la configuración Firebase |
| `verifyConfigurationMapping` | verification | Mapeo YAML → `SiteConfiguration`, enmascarado de secretos, coherencia del modo i18n |
| `collectSiteConfig` | collect | Inicializa la configuración Bakery |
| `collectSiteContext` | collect | Contexto del sitio → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | Contexto aumentado (segregación + enriquecimiento + presupuesto) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | Instala Chromium para E2E |

## Referencia DSL — `bakery { … }`

Propiedades de primer nivel: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`. Sub-bloques:

```kotlin
bakery {
    configPath = file("site.yml").absolutePath
    language = "fr"
    supportedLanguages = listOf("fr", "en", "ar")

    ia { baseUrl = "http://localhost:11434"; modelName = "gpt-oss:120b-cloud"; timeout = java.time.Duration.ofSeconds(120); enabled = true }
    googleForms { /* formId, width, height, allowMultiple */ }
    firebaseAuth { /* apiKey, authDomain, projectId */ }
    commentsConfig { /* enabled, collection */ }
    analytics { /* provider, domain, scriptSrc */ }
    newsletter { /* enabled, provider, endpoint */ }
    theme { /* mode, primaryColor, secondaryColor, fontFamily, logoUrl, faviconUrl, variant, … */ }
    layout { /* layoutType: FULL_WIDTH | SIDEBAR_LEFT | SIDEBAR_RIGHT | CENTERED */ }
    articleIntention { /* topic, ton, audience, keywords, lang */ }
    augmentedContext { /* budget + injection */ }
    scaffoldIntention { /* description, siteType, lang, projectName */ }
    themeIntention { /* description, variante, surcharges */ }
    i18nMigration { /* siteDir, languages, defaultLanguage, dryRun */ }
    contentI18nMigration { /* sourceDir, outputDir, sourceLanguage, targetLanguages, dryRun, excludePaths, parallelism, validation, reopenDivergent */ }
    i18nClient { /* sourceDirs, referenceLanguage, targetLanguages, dryRun (default true), propagate (default true) */ }
    a11y { /* auditDir, reportPath, conformanceLevel, failOnNonCompliant */ }
    netlify { /* siteId, tokenEnv, verifyUrl, exclude, message, force, dryRun, toml* */ }
    images { /* enabled, provider, providerOrder, style, scope, maxPerRun, width, height, force, dryRun */ }
}
```

`dryRun = true` por defecto en las intenciones de traducción: una invocación accidental
nunca llama al LLM facturable. Las sobrescrituras `-P` reflejan estos campos
(`contentI18nSource`, `contentI18nOutput`, `contentI18nTargetLangs`,
`contentI18nDryRun`, `i18nClientSource`, `i18nClientTargetLangs`,
`materializeSourceLang`, `templateSourceLang`, `templateTargetLangs`, …).

## Estructuras de sitio (modos data-free)

Un **modo** vive en `src/main/resources/site-<mode>/` (jbake.properties, contenido demo,
plantillas parametrizadas, `site.model.yml` con placeholders, assets). Una **instancia**
versiona un `site.model.yml` data-free (modo, placeholders de identidad, secciones,
plantillas, slots de chrome, forma i18n, guardas, y opcionales `subsite`, `appearance`,
`deployment`, `pos`) junto a su `site.yml` gitignored.

| Modo | Forma típica |
|------|--------------|
| `basic` | sitio mínimo (index, about, contact) |
| `blog` | blog con artículos, tags, archivos |
| `personal-brand` | sitio personal con blog, secciones y guardas de chrome |
| `pos` | sitio punto de venta: catálogo, oferta, checkout, payment-return, legal, contacto; bloque `pos:` |
| `software-lib` | sitio biblioteca de software / documentación; soporta montajes de subsitio |

Un subsitio (por ejemplo una documentación montada bajo `/magic-stick/`) es un
**overlay de instancia** de `software-lib` (`subsite { id, mount, parent }`), no un
modo nuevo. Los recursos de scaffold están protegidos por privacidad
(`SiteStructurePrivacyGuard`) y `captureSiteStructure` nunca lee cuerpos de contenido ni
`site.yml`.

## Informes y configuración de mantenimiento de variantes

Todas las tareas de mantenimiento/reapertura respetan la disposición de variantes
(`VariantLayout`): `referenceContent`, `blog`, `blockChecksums`, variantes bajo
`{bake}/i18n/{lang}/`. Las reglas son data-driven (etiquetas desde el archivo
`toc-title-labels.properties` del sitio, idioma de referencia y raíz de bake desde
propiedades), así el mismo plugin sirve sitios monolingües, i18n horneados e i18n cliente.

## Versión y canales

- La versión propia del plugin se deriva del catálogo workspace publicado
  (`ws.versions.bakery.plugin`); `-Pversion` la sobrescribe para un build por tag.
- `-Pchannel=central` (por defecto) resuelve `education.cccp:*` vía Maven Central y
  publica en Central + Plugin Portal. `-Pchannel=jitpack` es la proyección heredada,
  desactivada por defecto (nunca mezclada con coordenadas Central).
- Una versión está **publicada** solo cuando existe en el canal; una versión derivada no
  es una release (`BakeryPluginPublicationTest` lo garantiza).

## Contratos N0 (MEMPHIS)

Los contratos se resuelven desde `education.cccp:workspace-catalog` (fuente única de
versiones) y se consumen vía el catálogo `ws` / la plataforma BOM:

| Contrato | Proporciona |
|----------|-------------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 idiomas), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | propiedad de diagramas / puerto de traducción |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, contrato de sesión runtime, pool LLM |

## Dependencias clave

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — motor de sitio estático
- **Thymeleaf** `3.0.14.RELEASE` — tests de renderizado de plantillas
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — despliegue gh-pages
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagramas
- **LangChain4j** `1.22.0` + Ollama — servicio LLM (intenciones, traducción)
- **Arrow-kt** `2.3.0` — núcleo funcional (Either/NonEmptyList) en los seams
- **Rome** `2.1.0` — parseo RSS
- **Plugin Gradle Node** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## Organización de módulos

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # punto de entrada — registra tareas (estructura/verificación/mantenimiento incondicionales, el resto afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intenciones…)
│   ├── BakeryConstants.kt           # grupos de tareas y catálogo de idiomas compartido
│   ├── SiteConfiguration.kt         # modelo site.yml (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # modos data-free: modelo, validador, captura, verificación, guarda privacy, tareas
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # modelo punto de venta (PosSpec, validador, specs brand/commerce/firebase)
│   ├── i18n/
│   │   ├── repair/                  # reparaciones deterministas + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, informe de convergencia
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # i18n cliente (diccionarios, auditorías clave/cobertura/plantilla/catálogo)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, cableado/alcance Pagefind, switcher page-aware + reachability
│   ├── image/                       # cadena de providers (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # objetivo de despliegue aditivo (planner, cliente API, toml)
│   ├── a11y/                        # auditoría WCAG/RGAA (reglas, contraste, DSL)
│   ├── llm/                         # LlmService / pool Ollama, IaConfig
│   ├── article/ theme/ scaffold/    # DSL de intención
│   ├── contact/ dns/ tree/ pivot/ serve/ # endurecimiento contacto, cliente OVH, árbol de sitio, pivote, servidor estático
│   └── util/                        # Slugify, JsonEscape, DSL analytics/firebase/forms
├── src/functionalTest/kotlin/       # tests funcionales Gradle TestKit (shards A–F en CI)
├── src/e2eTest/kotlin/              # E2E Playwright
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 shards BDD en CI)
└── gradle/libs.versions.toml        # catálogo local (auto-versión + proyección de canal)
```

## CI

- `test.yml` ejecuta `ci/run.sh test` (unit) + **8 shards BDD** + **6 shards
  functional** + un job fixture POS + Node + E2E + un job coverage Kover fusionado;
  las guardas de cobertura de shards y lint se derivan del build script
  (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` con baseline **vacía**; una violación es un fallo real.
- Regla local: **compilar/hornear en local, tests en CI**; una CI roja es la única prueba.

## Endpoint LLM

Las tareas de traducción y autoría usan un endpoint compatible con Ollama configurado
mediante `bakery { ia { baseUrl, modelName, timeout, enabled } }` (endpoint por defecto de
Ollama: `http://localhost:11434`). La elección del modelo y las credenciales son
configuración de instancia y quedan fuera del repositorio.

## Objetivos de despliegue (Pages + Netlify)

`deploySite` (push Git, servido por GitHub Pages) no cambia. Netlify es un objetivo
**aditivo**: un sitio sin sección `netlify:` no ve ninguna tarea nueva.

```yaml
# site.yml — opcional
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # nunca un secreto
  tokenEnv: NETLIFY_AUTH_TOKEN                      # NOMBRE de la variable de entorno
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # smoke live opcional
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

Reglas:
- El payload es **compartido**: `build/<bake.destDirPath>` sobrevive a `deploySite`
  (solo se elimina el repositorio Git temporal), por lo que ambos objetivos entregan el mismo árbol.
- `CNAME`, `**/*.bak` y cualquier directorio `.git` nunca forman parte de un payload Netlify.
- Cascada: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  defectos; el token es un **nombre** de variable de entorno, nunca un valor.

## Build, tests y publicación

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # tests unitarios JUnit 5
./gradlew functionalTest                          # tests funcionales Gradle TestKit
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # E2E Playwright (instala Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # publicación local
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## Licencia

Apache License 2.0 — ver [`LICENCE`](../LICENCE).

---

_Parte del ecosistema CCCP Education — `groupId: education.cccp`._
