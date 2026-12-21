<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Guia do Plugin

> Guia do runner de tarefas e internos do plugin Gradle `bakery-plugin` — cada tarefa, sua configuração, os canais de publicação e a organização dos módulos. Para a configuração do build script e o exemplo YAML consumidor, ver o [README raiz](../../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Cobertura](https://img.shields.io/static/v1?label=cobertura&message=%E2%89%A585%25&color=green)]()
[![Licença](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licen%C3%A7a)](../LICENCE)

- **Versão**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **Publicação**: Maven Central (nmcp) **e** Gradle Plugin Portal (`publishPlugins`) — mesmo commit, tag `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Gate de cobertura**: `koverThresholdCheck` (≥ 85 %)

🌐 Idiomas: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | **Português** | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## Aplicar o plugin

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

Com um `configPath` válido o pipeline completo é registrado; sem ele (ou se o arquivo
falta/é inválido) o plugin entra em **modo scaffold-only** (`generateSite`,
`generateSiteFromIntention`, `deployProfile`). Tarefas de estrutura, aparência,
verificação do bake e manutenção de variantes são registradas **incondicionalmente**:
nunca exigem `site.yml`, o site fornece seus dados.

Linha de comando: `./gradlew <tarefa>` — adicione `-P<propriedade>=<valor>` para as
propriedades listadas em cada seção. `gradle.properties` é honrado para
`bakery.config.path=site.yml`.

## Consumo via runner-gradle (N3)

[`runner-gradle`](../../../runner-gradle) é o orquestrador fino do workspace (N3) que
aplica o plugin publicado e o aponta para um site por vez. Um repositório de site é
**data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`) — não possui build
Gradle próprio. O runner resolve o plugin pelo catálogo workspace publicado
(`ws.plugins.bakery`) e conecta a configuração do site indicado por `-PsiteName`:

- `-PsiteName=<domain>` (obrigatório) — seleciona o site; o caminho de config passa a ser
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` padrão `~/workspace/office`).
- `-Pchannel=central|jitpack` — canal de publicação usado na resolução
  catálogo/plugin (padrão `central`).
- Toda propriedade bakery `-P` passa intacta (`-Pstructure=…`, `-PsiteStructureRoot=…`,
  `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …).
- Encaminhamento LLM opt-in: `-PllmSingleEndpoint=<url>` (com `-PllmModel=<name>`) define um
  endpoint `ia { }` explícito, `-PllmPlantumlModel=<name>` roteia o modelo de diagramas e
  `-PiaParseRepairEnabled=true` ativa o reparo de parsing assistido.

A partir de `runner-gradle/`:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

O runner fixa o catálogo/BOM workspace para que cada site assado via N3 resolva o mesmo
plugin publicado e o mesmo conjunto de dependências. Um build consumidor direto (o exemplo
do [README raiz](../../README.md)) aplica o plugin por conta própria; ambos os caminhos
exercitam as mesmas tarefas e o mesmo contrato `site.yml` / `site.model.yml`.

## Catálogo de tarefas

### Ciclo de vida e entrega

| Tarefa | Grupo | O que faz |
|--------|-------|-----------|
| `bake` | — | Render de referência JBake |
| `bakeVariants` | transform | Assa cada variante `i18n/{lang}/` implantável com o motor compatível com diagramas |
| `pagefind` | transform | Indexa a árvore assada com Pagefind (por idioma) |
| `validateSearchIndex` | validate | Guarda: um índice não vazio por idioma encenado |
| `serve` | info | Servidor estático da árvore assada (referência + variantes). `-PservePort` (padrão `8820`) |
| `publishSite` | publish | Agregado: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | Push JGit da árvore assada / maquete / arquivos de perfil |
| `pushCiMirror` | deploy | Publica a fonte do site + overlay espelho CI (`pushCiMirror`) |
| `deployNetlify` | deploy | Implantação por upload direto para Netlify (digest-aware, `dryRun` disponível) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | Todos os alvos configurados (Pages + Netlify) |
| `generateNetlifyToml` | deploy | Escreve `netlify.toml`, `_headers`, `_redirects` (saída opt-in apenas) |
| `provisionDns` | deploy | Reconcilia registros DNS OVH contra a seção `dns:` (dry-run por padrão) |

### Estruturas de site e verificação data-only

| Tarefa | Grupo | Contrato e configuração |
|--------|-------|-------------------------|
| `generateSite` | generate | Scaffold determinístico. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | Deriva um `site.model.yml` de caminhos e `jbake.properties` (nunca corpos nem `site.yml`) |
| `verifySiteStructure` | — | Guarda do contrato de estrutura. `-PsiteStructureRoot` (`.`), `-PsiteStructureModel` (`<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | Executa as passadas de aparência declaradas em `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | verification | Manifesto golden estrutural e guarda de deriva. `-PbakeDir` (`build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | Verifica variantes assadas e diagramas. `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | Audita o artefato implantado contra `deployment:`. `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### Conteúdo e i18n

| Tarefa | Grupo | O que faz |
|--------|-------|-----------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | Scaffold, artigo e tema assistidos por LLM a partir das intenções do DSL |
| `generateArticleImages` | generate | Cartões de artigo / `og:image` da cadeia de providers (opt-in, cache por manifesto) |
| `migrateToI18n` | transform | Migra templates para `i18n/{lang}/`, extrai mensagens (`i18nMigration {}`) |
| `migrateContentI18n` | transform | Tradução delta de artigos via `document-gradle` (`contentI18nMigration {}`), block-aware, retry de blocos `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | Localiza templates; materializa uma árvore implantável de um bundle congelado (zero LLM) |
| `translateI18nClient` | transform | Tradução delta de dicionários JS (`i18nClient {}`), catálogos aninhados suportados |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Seletor de idioma same-page, chrome SEO, `<head>` localizado por variante |
| `injectRtlDirection` | transform | Adiciona `:jbake-lang:` e direção RTL (`ar`, `ur`, `fa`) aos artigos traduzidos |
| `scaffoldContactSec` | transform | Scaffold endurecido do formulário de contato (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | Converte um arquivo AsciiDoc em pivô YAML (separação estrutura/conteúdo) |

Guarda de qualidade das respostas LLM: uma recusa ou vazamento de raciocínio é uma falha
de tradução, nunca um arquivo escrito (`LlmResponseQuality`). Opções `ia {}`: `baseUrl`,
`modelName`, `timeout`, `enabled`, `plantumlModelName` (modelo dedicado a
diagramas), `parseRepairEnabled` (reparo de parsing assistido opt-in).

### Manutenção e reabertura de variantes (determinística, sem LLM)

| Par de tarefas | Predicado |
|----------------|-----------|
| `scanVariantDefects` / `repairVariantDefects` | Frontmatter estrutural, rótulo PlantUML, macro toc, opções de tabela, sentinelas LLM |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | Vazamento de referência / sentinela modelo em artigos **e** templates |
| `scanFrozenProse` / `reopenFrozenProse` | Prosa de referência ainda verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | Quebra de linha bruta em rótulo PlantUML entre aspas (retry cirúrgico do bloco) |
| `scanRefusals` / `reopenRefusals` | Recusa LLM (no nível de bloco quando a estrutura alinha) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | Diagrama ainda no idioma de referência; artigos divergentes neutralizados |
| `reportConvergence` | Relatório de convergência por idioma (`build/bakery/convergence-report.adoc`) |

Configuração: `-PvariantBakeRoot` (`jbake`), `-PvariantLanguages` (CSV, padrão: cada
variante), `-PreferenceLanguage` (`fr`), `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`), `-PconvergenceSiteName`. Os relatórios vão para
`build/bakery/*.txt`; cada escrita é delta-only (lei da economia de tinta). Um rótulo
`toc-title` ausente falha com mensagem acionável.

### Auditorias e validação

| Tarefa | Grupo | O que faz |
|--------|-------|-----------|
| `accessibilityAudit` | audit | Auditoria WCAG/RGAA do site assado (JSON/ASCII) — DSL `a11y {}` |
| `validateFirebaseConfig` | validate | Coerência da configuração Firebase |
| `verifyConfigurationMapping` | verification | Mapeamento YAML → `SiteConfiguration`, mascaramento de segredos, coerência do modo i18n |
| `collectSiteConfig` | collect | Inicializa a configuração Bakery |
| `collectSiteContext` | collect | Contexto do site → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | Contexto aumentado (segregação + enriquecimento + orçamento) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | Instala Chromium para E2E |

## Referência DSL — `bakery { … }`

Propriedades de primeiro nível: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`. Sub-blocos:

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

`dryRun = true` por padrão nas intenções de tradução: uma invocação acidental nunca chama
o LLM tarifado. As sobrescritas `-P` refletem esses campos (`contentI18nSource`,
`contentI18nOutput`, `contentI18nTargetLangs`, `contentI18nDryRun`, `i18nClientSource`,
`i18nClientTargetLangs`, `materializeSourceLang`, `templateSourceLang`,
`templateTargetLangs`, …).

## Estruturas de site (modos data-free)

Um **modo** vive em `src/main/resources/site-<mode>/` (jbake.properties, conteúdo demo,
templates parametrizados, `site.model.yml` com placeholders, assets). Uma **instância**
versiona um `site.model.yml` data-free (modo, placeholders de identidade, seções,
templates, slots de chrome, forma i18n, guardas, e opcionais `subsite`, `appearance`,
`deployment`, `pos`) ao lado de seu `site.yml` gitignored.

| Modo | Forma típica |
|------|--------------|
| `basic` | site mínimo (index, about, contact) |
| `blog` | blog com artigos, tags, arquivos |
| `personal-brand` | site pessoal com blog, seções e guardas de chrome |
| `pos` | site ponto de venda: catálogo, oferta, checkout, payment-return, legal, contato; bloco `pos:` |
| `software-lib` | site biblioteca de software / documentação; suporta montagens de subsite |

Um subsite (por exemplo documentação montada sob `/magic-stick/`) é um **overlay de
instância** de `software-lib` (`subsite { id, mount, parent }`), não um modo novo. Os
recursos de scaffold são protegidos por privacidade (`SiteStructurePrivacyGuard`) e
`captureSiteStructure` nunca lê corpos de conteúdo nem `site.yml`.

## Relatórios e configuração de manutenção de variantes

Todas as tarefas de manutenção/reabertura honram a disposição de variantes
(`VariantLayout`): `referenceContent`, `blog`, `blockChecksums`, variantes em
`{bake}/i18n/{lang}/`. As regras são data-driven (rótulos do arquivo
`toc-title-labels.properties` do site, idioma de referência e raiz de bake das
propriedades), assim o mesmo plugin serve sites monolíngues, i18n assados e i18n cliente.

## Versão e canais

- A versão própria do plugin deriva do catálogo workspace publicado
  (`ws.versions.bakery.plugin`); `-Pversion` a sobrescreve para um build por tag.
- `-Pchannel=central` (padrão) resolve `education.cccp:*` via Maven Central e publica
  em Central + Plugin Portal. `-Pchannel=jitpack` é a projeção legada, desativada por
  padrão (nunca misturada com coordenadas Central).
- Uma versão é **publicada** apenas quando existe no canal; uma versão derivada não é
  uma release (`BakeryPluginPublicationTest` garante isso).

## Contratos N0 (MEMPHIS)

Os contratos são resolvidos de `education.cccp:workspace-catalog` (fonte única de
versões) e consumidos via o catálogo `ws` / a plataforma BOM:

| Contrato | Fornece |
|----------|---------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 idiomas), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | propriedade de diagramas / porta de tradução |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, contrato de sessão runtime, pool LLM |

## Dependências-chave

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — motor de site estático
- **Thymeleaf** `3.0.14.RELEASE` — testes de renderização de templates
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — implantação gh-pages
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — diagramas
- **LangChain4j** `1.22.0` + Ollama — serviço LLM (intenções, tradução)
- **Arrow-kt** `2.3.0` — núcleo funcional (Either/NonEmptyList) nos seams
- **Rome** `2.1.0` — parsing RSS
- **Plugin Gradle Node** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## Organização dos módulos

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # ponto de entrada — registra tarefas (estrutura/verificação/manutenção incondicionais, o resto afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, intenções…)
│   ├── BakeryConstants.kt           # grupos de tarefas e catálogo de idiomas compartilhado
│   ├── SiteConfiguration.kt         # modelo site.yml (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # modos data-free: modelo, validador, captura, verificação, guarda privacy, tarefas
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # modelo ponto de venda (PosSpec, validador, specs brand/commerce/firebase)
│   ├── i18n/
│   │   ├── repair/                  # reparos determinísticos + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, relatório de convergência
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # i18n cliente (dicionários, auditorias chave/cobertura/template/catálogo)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, fiação/escopo Pagefind, switcher page-aware + reachability
│   ├── image/                       # cadeia de providers (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # alvo de implantação aditivo (planner, cliente API, toml)
│   ├── a11y/                        # auditoria WCAG/RGAA (regras, contraste, DSL)
│   ├── llm/                         # LlmService / pool Ollama, IaConfig
│   ├── article/ theme/ scaffold/    # DSL de intenção
│   ├── contact/ dns/ tree/ pivot/ serve/ # endurecimento contato, cliente OVH, árvore de site, pivô, servidor estático
│   └── util/                        # Slugify, JsonEscape, DSL analytics/firebase/forms
├── src/functionalTest/kotlin/       # testes funcionais Gradle TestKit (shards A–F na CI)
├── src/e2eTest/kotlin/              # E2E Playwright
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 shards BDD na CI)
└── gradle/libs.versions.toml        # catálogo local (auto-versão + projeção de canal)
```

## CI

- `test.yml` executa `ci/run.sh test` (unit) + **8 shards BDD** + **6 shards functional**
  + um job fixture POS + Node + E2E + um job coverage Kover mesclado; as guardas de
  cobertura de shards e lint derivam do build script (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` com baseline **vazia**; uma violação é uma falha real.
- Regra local: **compilar/assar localmente, testes na CI**; uma CI vermelha é a única prova.

## Endpoint LLM

As tarefas de tradução e autoria usam um endpoint compatível com Ollama configurado via
`bakery { ia { baseUrl, modelName, timeout, enabled } }` (endpoint padrão do Ollama:
`http://localhost:11434`). A escolha do modelo e as credenciais são configuração de
instância e ficam fora do repositório.

## Alvos de implantação (Pages + Netlify)

`deploySite` (push Git, servido pelo GitHub Pages) é inalterado. Netlify é um alvo
**aditivo**: um site sem seção `netlify:` não vê nenhuma tarefa nova.

```yaml
# site.yml — opcional
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # nunca um segredo
  tokenEnv: NETLIFY_AUTH_TOKEN                      # NOME da variável de ambiente
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # smoke live opcional
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

Regras:
- O payload é **compartilhado**: `build/<bake.destDirPath>` sobrevive ao `deploySite`
  (apenas o repositório Git temporário é removido), então ambos os alvos entregam a mesma árvore.
- `CNAME`, `**/*.bak` e qualquer diretório `.git` nunca fazem parte de um payload Netlify.
- Cascata: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  padrões; o token é um **nome** de variável de ambiente, nunca um valor.

## Build, testes e publicação

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # testes unitários JUnit 5
./gradlew functionalTest                          # testes funcionais Gradle TestKit
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # E2E Playwright (instala Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # publicação local
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## Licença

Apache License 2.0 — ver [`LICENCE`](../LICENCE).

---

_Parte do ecossistema CCCP Education — `groupId: education.cccp`._
