<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Ejemplo de Consumidor

> Consumidor clonable del plugin `bakery-gradle` — configuración del build script y de `site.yml` para un generador de sitios estáticos construido sobre **JBake 2.7.0 + Thymeleaf**, con estructuras de sitio data-free, i18n en 22 idiomas, mantenimiento determinista de variantes, autoría asistida por LLM y entrega multicanal.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Licencia](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=Licencia)](../bakery-plugin/LICENCE)

- **Versión del plugin**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Publicación**: Maven Central **y** Gradle Plugin Portal — mismo commit, tag `vX.Y.Z`

🌐 Idiomas: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | **Español** | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## Qué es este repositorio

Este repositorio es un **ejemplo de consumidor listo para clonar**: el build raíz aplica
el plugin publicado exactamente como lo haría un proyecto externo y muestra la
configuración esperada de `site.yml`. El plugin vive en su propio **build independiente**
bajo [`bakery-plugin/`](../bakery-plugin/README.md) (su wrapper, settings, catálogo de
versiones, fuentes, tests y CI). La raíz nunca construye el plugin: consume una versión
publicada.

```
.
├── build.gradle.kts              # build consumidor — aplica education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # catálogo consumidor mínimo (versiones del plugin)
├── site.yml                      # valores de instancia y secretos (gitignored — nunca commitear)
├── site/                         # contenido, plantillas y assets JBake (sitio demo)
├── maquette/                     # maqueta UI y assets cliente
└── bakery-plugin/                # build independiente del plugin (ver su README para la guía del runner de tareas)
```

`site.yml` está **gitignored** y contiene los valores de instancia (host, marca, repositorio,
tokens, providers). La estructura versionada pertenece a `site.model.yml` (ver más abajo).

## Inicio rápido

```bash
git clone <url-del-repositorio>
cd bakery-gradle

./gradlew tasks                       # el build consumidor resuelve el plugin publicado
./gradlew bake                        # renderiza el sitio demo con JBake
./gradlew serve                       # sirve el sitio horneado en local (puerto 8820)
```

Para ejercitar un build local del plugin en lugar de la versión publicada:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Consumir el plugin en un build script

`settings.gradle.kts` resuelve el plugin desde los repositorios estándar
(`mavenLocal()` da prioridad a un build publicado localmente):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` aplica el plugin y apunta a la configuración YAML:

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

`configPath` también puede venir de `gradle.properties` (`bakery.config.path=site.yml`)
o de la línea de comandos (`-Pbakery.config.path=site.yml`). Cuando `configPath` está
ausente, falta o es inválido, el plugin entra en **modo scaffold-only**:
`generateSite`, `generateSiteFromIntention` y `deployProfile` siguen disponibles.
Todas las demás rutas de `site.yml` (`bake.srcPath`, `pushPage.from`, `pushMaquette.from`,
`pushProfile.from`) se resuelven relativas al directorio del archivo de configuración.

## Configuración YAML — `site.yml`

Las secciones de primer nivel son opcionales: un sitio solo activa lo que declara. Los
secretos viven aquí (el archivo está gitignored) y se enmascaran en logs y reportes.

### Bake y despliegue

```yaml
bake:
  srcPath: "site"          # raíz fuente JBake (content, templates, assets)
  destDirPath: "bake"      # salida horneada, relativa al directorio de build
  cname: ""                # CNAME escrito en el payload de Pages

pushPage:                  # despliegue GitHub Pages (git push, JGit)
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

pushMaquette:              # opcional: empuja la maqueta UI
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # opcional: empuja archivos de perfil (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # opcional: publica fuente del sitio + espejo CI hacia otro repo
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### Idioma e i18n

```yaml
language: "fr"             # idioma de referencia activo
supportedLanguages: [fr, en, ar]   # restricción opcional (catálogo N0: 22 idiomas)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # vacío = catálogo N0
  dictionaries: []         # modo client: rutas i18n*.js (autodetectadas por convención)
```

- `baked` — un árbol de variantes por idioma bajo `{bake}/i18n/{lang}/`, horneado
  con su propio head, su bundle Pagefind y su selector de idioma.
- `client` — un solo árbol más diccionarios JS conmutados en tiempo de ejecución, con
  cobertura de claves y paridad de publicación.
- `none` — sitio monolingüe.
- `auto` (por defecto) — la disposición decide (variantes → `baked`, diccionarios →
  `client`, ninguno → `none`). Un modo explícito que contradice el árbol es un error de
  configuración (`verifyConfigurationMapping`).

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: inyecta canonical, hreflang, OG, Twitter, JSON-LD
  siteName: "<nombre del sitio>"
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

netlify:                   # objetivo aditivo opt-in (API de upload directo)
  siteId: "<site-id>"      # nunca un secreto
  tokenEnv: NETLIFY_AUTH_TOKEN   # NOMBRE de la variable de entorno, nunca su valor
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

dns:                       # aprovisionamiento OVH opt-in (dry-run por defecto)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### Imágenes de artículos, seguridad del formulario, chrome del sitio

```yaml
images:                    # tarjetas de artículo IA / og:image opt-in (cadena de providers)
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
  # las credenciales de provider son NOMBRES de variables de entorno
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — nunca valores en línea

contact:                   # endurecimiento del formulario de contacto opt-in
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

Las secciones heredadas `firebase`, `googleForms`, `firebaseAuth`, `comments`,
`analytics`, `newsletter` y `ollama` siguen soportadas con la misma forma (ver
`SiteConfiguration.kt`). `ollama` contiene el endpoint/modelo LLM usado por las tareas
de traducción; el DSL `bakery { ia { … } }` es el punto de entrada preferido.

## Estructura de sitio data-free — `site.model.yml`

Un sitio puede versionar un **contrato de estructura** junto a su `site.yml` gitignored.
El modelo no contiene prosa ni secretos: los valores de identidad son `{{placeholders}}`
resueltos desde `site.yml` en tiempo de ejecución. El parseo es estricto — una clave
desconocida falla de forma explícita.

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

Bloques opcionales:

- `subsite: { id, mount, parent }` — un subsitio montado bajo una ruta (por ejemplo un
  sitio de documentación bajo `/magic-stick/`) es una **instancia** de un modo existente,
  no un modo nuevo.
- `appearance:` — declara las pasadas de apariencia (leyenda de contacto, alcance
  Pagefind, cableado de búsqueda, hreflang, selector de idioma, chrome de cabecera,
  superficies de chrome, SEO sitemap/robots). Etiquetas, slots, anclas y marcadores son
  datos del sitio.
- `deployment:` — política de auditoría de despliegue y baselines de
  artefactos/diagramas/cobertura de idiomas consumidas por `verifyDeployedSite`.
- `pos:` — solo para `mode: pos`; contiene los datos del punto de venta (precios,
  formaciones, workflows, brand book, contratos Firebase/Firestore), validados fail-fast.

Tareas de estructura (no requieren `site.yml`):

| Tarea | Propósito |
|-------|-----------|
| `generateSite -Pstructure=<mode>` | Scaffold determinista desde un modo (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | Deriva un `site.model.yml` de un sitio (rutas + `jbake.properties`, nunca cuerpos de contenido ni `site.yml`) |
| `verifySiteStructure` | Guarda de contrato: directorios, plantillas, contenido, disposición i18n, montaje de subsitio, privacidad |
| `applySiteAppearance` | Aplica las pasadas de apariencia declaradas en `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | Huella de un árbol horneado y falla ante deriva estructural (roles/slots, nunca prosa) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | Verifica variantes horneadas y diagramas renderizados contra el árbol de referencia |
| `verifyDeployedSite` / `reportDeployedSite` | Audita el artefacto desplegado contra la política `deployment:` y las baselines |

Propiedades útiles: `-PsiteStructureRoot=<dir>` (por defecto `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`.

## Comandos diarios

```bash
./gradlew generateSite -Pstructure=pos            # scaffold determinista
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # árbol de referencia JBake
./gradlew bakeVariants                            # cada variante i18n desplegable
./gradlew pagefind                                # índice de búsqueda full-text
./gradlew serve                                   # servidor estático local (puerto 8820, -PservePort)
./gradlew publishSite                             # bake (+ variantes, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # todos los objetivos configurados (Pages + Netlify)
```

El catálogo completo de tareas (traducción i18n, mantenimiento y reapertura de
variantes, auditorías, imágenes, Netlify, DNS) y todas las propiedades `-P` están
documentados en la [guía del plugin](../bakery-plugin/README.md).

## Requisitos previos

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper incluido en cada consumidor)
- **Node.js** 26 (Pagefind, Playwright, vía el plugin Gradle Node `7.1.0`)
- **Ollama** para tareas de traducción y autoría — rotación `11437–11465`;
  `11435–11436` prohibidos; `11434` reservado (dogfooding explícito únicamente).
  Modelos permitidos: `gpt-oss:120b-cloud`, `gemma4:31b-cloud`,
  `deepseek-v4.1-flash:cloud`. La CI usa puertos dedicados `11466–11467` con
  `qwen3:0.6b`.

## Solución de problemas

| Síntoma | Solución |
|---------|----------|
| `configPath is not set` | Definir `bakery { configPath = "site.yml" }`, `bakery.config.path` en `gradle.properties`, o `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | Corregir el YAML; el plugin vuelve a scaffold-only |
| `Unknown site structure '<mode>'` | Usar `basic`, `blog`, `personal-brand`, `pos` o `software-lib` |
| `i18n.mode=baked requires a variants tree` | Crear `{bake}/i18n/{lang}/` o usar `mode: auto` |
| `missing toc-title label` | Proporcionar el archivo de datos del sitio vía `-PvariantTocTitleLabels=<file.properties>` |
| Falta token de Netlify | Exportar la variable de entorno nombrada por `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Falta Chromium de Playwright | `./gradlew installPlaywright` |
| Push gh-pages rechazado | Verificar credenciales JGit y `pushPage` en `site.yml` |

Ver [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) para la gobernanza y
[`bakery-plugin/README.md`](../bakery-plugin/README.md) para la guía del runner de
tareas e internos del plugin.

## Licencia

Apache License 2.0 — ver [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE).

---

_Parte del ecosistema CCCP Education — `groupId: education.cccp`._
