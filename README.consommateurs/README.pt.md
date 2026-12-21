<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Exemplo de Consumidor

> Consumidor clonável do plugin `bakery-gradle` — configuração do build script e do `site.yml` para um gerador de sites estáticos construído sobre **JBake 2.7.0 + Thymeleaf**, com estruturas de site data-free, i18n em 22 idiomas, manutenção determinística de variantes, autoria assistida por LLM e entrega multicanal.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Licença](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licen%C3%A7a)](../bakery-plugin/LICENCE)

- **Versão do plugin**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Publicação**: Maven Central **e** Gradle Plugin Portal — mesmo commit, tag `vX.Y.Z`

🌐 Idiomas: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | **Português** | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## O que é este repositório

Este repositório é um **exemplo de consumidor pronto para clonar**: o build raiz aplica o
plugin publicado exatamente como um projeto externo faria e mostra a configuração
esperada do `site.yml`. O plugin vive em seu próprio **build independente** em
[`bakery-plugin/`](../bakery-plugin/README.md) (seu wrapper, settings, catálogo de
versões, fontes, testes e CI). A raiz nunca compila o plugin: consome uma versão publicada.

```
.
├── build.gradle.kts              # build consumidor — aplica education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # catálogo consumidor mínimo (versões do plugin)
├── site.yml                      # valores de instância e segredos (gitignored — nunca commitar)
├── site/                         # conteúdo, templates e assets JBake (site demo)
├── maquette/                     # maquete UI e assets cliente
└── bakery-plugin/                # build independente do plugin (ver seu README para o guia do runner de tarefas)
```

`site.yml` é **gitignored** e carrega os valores de instância (host, marca, repositório,
tokens, providers). A estrutura versionada pertence ao `site.model.yml` (ver abaixo).

## Início rápido

```bash
git clone <url-do-repositório>
cd bakery-gradle

./gradlew tasks                       # o build consumidor resolve o plugin publicado
./gradlew bake                        # renderiza o site demo com JBake
./gradlew serve                       # serve o site assado localmente (porta 8820)
```

Para exercitar um build local do plugin em vez da versão publicada:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Consumir o plugin em um build script

`settings.gradle.kts` resolve o plugin dos repositórios padrão (`mavenLocal()` dá
prioridade a um build publicado localmente):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` aplica o plugin e aponta para a configuração YAML:

```kotlin
plugins {
    id("education.cccp.bakery") version "0.0.85"
}

bakery {
    configPath = file("site.yml").absolutePath
    language = "fr"
    ia {
        baseUrl = "http://localhost:11464"
        modelName = "gpt-oss:120b-cloud"
    }
}
```

`configPath` também pode vir do `gradle.properties` (`bakery.config.path=site.yml`) ou
da linha de comando (`-Pbakery.config.path=site.yml`). Quando `configPath` está ausente,
faltando ou inválido, o plugin entra em **modo scaffold-only**: `generateSite`,
`generateSiteFromIntention` e `deployProfile` continuam disponíveis. Todos os demais
caminhos do `site.yml` (`bake.srcPath`, `pushPage.from`, `pushMaquette.from`,
`pushProfile.from`) são resolvidos relativos ao diretório do arquivo de configuração.

## Configuração YAML — `site.yml`

As seções de primeiro nível são opcionais: um site só ativa o que declara. Os segredos
vivem aqui (o arquivo é gitignored) e são mascarados em logs e relatórios.

### Bake e implantação

```yaml
bake:
  srcPath: "site"          # raiz fonte JBake (content, templates, assets)
  destDirPath: "bake"      # saída assada, relativa ao diretório de build
  cname: ""                # CNAME escrito no payload Pages

pushPage:                  # implantação GitHub Pages (git push, JGit)
  from: "bake"
  to: "cvs"
  repo:
    name: "site-pages"
    repository: "https://github.com/<org>/<repo>.git"
    credentials:
      username: "<user>"
      password: "<token>"
  branch: "gh-pages"
  message: "publish site"

pushMaquette:              # opcional: envia a maquete UI
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # opcional: envia arquivos de perfil (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # opcional: publica fonte do site + espelho CI para outro repo
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### Idioma e i18n

```yaml
language: "fr"             # idioma de referência ativo
supportedLanguages: [fr, en, ar]   # restrição opcional (catálogo N0: 22 idiomas)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # vazio = catálogo N0
  dictionaries: []         # modo client: caminhos i18n*.js (autodetectados por convenção)
```

- `baked` — uma árvore de variantes por idioma em `{bake}/i18n/{lang}/`, assada
  com seu próprio head, bundle Pagefind e seletor de idioma.
- `client` — uma única árvore mais dicionários JS trocados em tempo de execução, com
  cobertura de chaves e paridade de publicação.
- `none` — site monolíngue.
- `auto` (padrão) — a disposição decide (variantes → `baked`, dicionários → `client`,
  nenhum → `none`). Um modo explícito que contradiz a árvore é um erro de configuração
  (`verifyConfigurationMapping`).

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: injeta canonical, hreflang, OG, Twitter, JSON-LD
  siteName: "<nome do site>"
  brand: "<marca>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<autor>"
    url: "https://example.org/about/"
    jobTitle: "<cargo>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # alvo aditivo opt-in (API de upload direto)
  siteId: "<site-id>"      # nunca um segredo
  tokenEnv: NETLIFY_AUTH_TOKEN   # NOME da variável de ambiente, nunca seu valor
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"
  toml:
    enabled: false
    publishDir: ""
    notFound: "/404.html"
    securityHeaders: true
    redirects: false

dns:                       # provisionamento OVH opt-in (dry-run por padrão)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### Imagens de artigos, segurança do formulário, chrome do site

```yaml
images:                    # cartões de artigo IA / og:image opt-in (cadeia de providers)
  enabled: false
  provider: "auto"         # auto | cloudflare-flux | huggingface | gemini | qwen-image | pollinations
  providerOrder: [cloudflare-flux, huggingface, gemini, qwen-image, pollinations]
  style: "editorial illustration, flat, clean"
  scope: "homepage"
  maxPerRun: 25
  width: 1024
  height: 1024
  force: false
  dryRun: false
  timeoutSeconds: 60
  # as credenciais dos providers são NOMES de variáveis de ambiente
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — nunca valores inline

contact:                   # endurecimento do formulário de contato opt-in
  enabled: false
  endpointUrl: ""
  firestoreCollection: "contacts"
  turnstile: { siteKey: "" }
  maxHpFields: 1
  minRenderTimeMs: 2500
  rateLimit: { perHour: 3, perDay: 30 }
  dailyGlobalCap: 50

theme:
  mode: "auto"             # auto | light | dark
  primaryColor: "#0d6efd"
  secondaryColor: "#6c757d"
  fontFamily: ""
  logoUrl: ""
  faviconUrl: ""

layout:
  layoutType: FULL_WIDTH   # FULL_WIDTH | SIDEBAR_LEFT | SIDEBAR_RIGHT | CENTERED
```

As seções legadas `firebase`, `googleForms`, `firebaseAuth`, `comments`, `analytics`,
`newsletter` e `ollama` continuam suportadas com a mesma forma (ver
`SiteConfiguration.kt`). `ollama` carrega o endpoint/modelo LLM usado pelas tarefas de
tradução; o DSL `bakery { ia { … } }` é o ponto de entrada preferido.

## Estrutura de site data-free — `site.model.yml`

Um site pode versionar um **contrato de estrutura** ao lado de seu `site.yml`
gitignored. O modelo não contém prosa nem segredo: os valores de identidade são
`{{placeholders}}` resolvidos do `site.yml` em tempo de execução. O parsing é estrito —
uma chave desconhecida falha explicitamente.

```yaml
schemaVersion: 1
mode: personal-brand      # basic | blog | personal-brand | pos | software-lib
identity:
  name: "{{site.name}}"
  host: "{{site.host}}"
  defaultLocale: fr
i18n:
  mode: baked             # auto | baked | client | none
  source: fr
  languages: [fr, en]
structure:
  bakeRoot: jbake
  content: content
  templates: templates
  assets: assets
  i18n: i18n
  maquette: maquette
sections:
  - { id: home, path: "", type: page, template: index }
  - { id: blog, path: blog, type: index, template: blog, content: blog.adoc }
templates:
  required: [index, page, post, blog, header, menu, footer, sitemap, feed]
  fragments: []
chrome:
  slots:
    header: { keys: [nav.blog, nav.contact] }
guards:
  artifactIntegrity: true
  languageCoverage: true
  referenceLanguage: true
  draftExclusion: true
  langSwitchReachability: true
```

Blocos opcionais:

- `subsite: { id, mount, parent }` — um subsite montado sob um caminho (por exemplo um
  site de documentação sob `/magic-stick/`) é uma **instância** de um modo existente,
  não um novo modo.
- `appearance:` — declara as passadas de aparência (legenda de contato, escopo
  Pagefind, fiação de busca, hreflang, seletor de idioma, chrome de cabeçalho,
  superfícies de chrome, SEO sitemap/robots). Rótulos, slots, âncoras e marcadores são
  dados do site.
- `deployment:` — política de auditoria de implantação e baselines de
  artefatos/diagramas/cobertura de idiomas consumidas por `verifyDeployedSite`.
- `pos:` — apenas para `mode: pos`; carrega os dados do ponto de venda (preços,
  formações, workflows, brand book, contratos Firebase/Firestore), validados fail-fast.

Tarefas de estrutura (não exigem `site.yml`):

| Tarefa | Propósito |
|--------|-----------|
| `generateSite -Pstructure=<mode>` | Scaffold determinístico a partir de um modo (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | Deriva um `site.model.yml` de um site (caminhos + `jbake.properties`, nunca corpos de conteúdo nem `site.yml`) |
| `verifySiteStructure` | Guarda de contrato: diretórios, templates, conteúdo, disposição i18n, montagem de subsite, privacidade |
| `applySiteAppearance` | Aplica as passadas de aparência declaradas em `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | Impressão digital de árvore assada e falha em deriva estrutural (papéis/slots, nunca prosa) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | Verifica variantes assadas e diagramas renderizados contra a árvore de referência |
| `verifyDeployedSite` / `reportDeployedSite` | Audita o artefato implantado contra a política `deployment:` e baselines |

Propriedades úteis: `-PsiteStructureRoot=<dir>` (padrão `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`.

## Comandos do dia a dia

```bash
./gradlew generateSite -Pstructure=pos            # scaffold determinístico
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # árvore de referência JBake
./gradlew bakeVariants                            # cada variante i18n implantável
./gradlew pagefind                                # índice de busca full-text
./gradlew serve                                   # servidor estático local (porta 8820, -PservePort)
./gradlew publishSite                             # bake (+ variantes, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # todos os alvos configurados (Pages + Netlify)
```

O catálogo completo de tarefas (tradução i18n, manutenção e reabertura de variantes,
auditorias, imagens, Netlify, DNS) e todas as propriedades `-P` estão documentados no
[guia do plugin](../bakery-plugin/README.md).

## Pré-requisitos

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper incluído em cada consumidor)
- **Node.js** 26 (Pagefind, Playwright, via o plugin Gradle Node `7.1.0`)
- **Ollama** para tradução e autoria — rotação `11437–11465`; `11435–11436` proibidos;
  `11434` reservado (dogfooding explícito apenas). Modelos permitidos:
  `gpt-oss:120b-cloud`, `gemma4:31b-cloud`, `deepseek-v4.1-flash:cloud`. A CI usa
  portas dedicadas `11466–11467` com `qwen3:0.6b`.

## Solução de problemas

| Sintoma | Solução |
|---------|---------|
| `configPath is not set` | Definir `bakery { configPath = "site.yml" }`, `bakery.config.path` no `gradle.properties`, ou `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | Corrigir o YAML; o plugin volta ao scaffold-only |
| `Unknown site structure '<mode>'` | Usar `basic`, `blog`, `personal-brand`, `pos` ou `software-lib` |
| `i18n.mode=baked requires a variants tree` | Criar `{bake}/i18n/{lang}/` ou usar `mode: auto` |
| `missing toc-title label` | Fornecer o arquivo de dados do site via `-PvariantTocTitleLabels=<file.properties>` |
| Token Netlify ausente | Exportar a variável de ambiente nomeada por `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Chromium Playwright ausente | `./gradlew installPlaywright` |
| Push gh-pages recusado | Verificar credenciais JGit e `pushPage` no `site.yml` |

Ver [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) para governança e
[`bakery-plugin/README.md`](../bakery-plugin/README.md) para o guia do runner de tarefas
e internos do plugin.

## Licença

Apache License 2.0 — ver [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE).

---

_Parte do ecossistema CCCP Education — `groupId: education.cccp`._
