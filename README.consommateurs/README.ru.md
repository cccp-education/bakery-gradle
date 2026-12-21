<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Пример потребителя

> Клонируемый пример потребителя плагина `bakery-gradle` — настройка build-скрипта и `site.yml` для генератора статических сайтов на **JBake 2.7.0 + Thymeleaf**, с data-free структурами сайта, i18n на 22 языках, детерминированным обслуживанием вариантов, LLM-ассистированным созданием контента и многоканальной доставкой.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Лицензия](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=%D0%9B%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F)](../bakery-plugin/LICENCE)

- **Версия плагина**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Публикация**: Maven Central **и** Gradle Plugin Portal — один коммит, тег `vX.Y.Z`

🌐 Языки: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | **Русский** | [اردو](README.ur.md)

---

## Что это за репозиторий

Этот репозиторий — **готовый к клонированию пример потребителя**: корневой build применяет
опубликованный плагин так же, как это сделал бы внешний проект, и показывает ожидаемую
конфигурацию `site.yml`. Сам плагин живёт в **независимой сборке** в
[`bakery-plugin/`](../bakery-plugin/README.md) (свой wrapper, settings, каталог версий,
исходники, тесты и CI). Корень никогда не собирает плагин: он потребляет опубликованную версию.

```
.
├── build.gradle.kts              # build потребителя — применяет education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # минимальный каталог потребителя (версии плагина)
├── site.yml                      # значения экземпляра и секреты (gitignored — никогда не коммитить)
├── site/                         # контент, шаблоны и assets JBake (демо-сайт)
├── maquette/                     # UI-макет и клиентские assets
└── bakery-plugin/                # независимая сборка плагина (см. его README для руководства по запуску задач)
```

`site.yml` находится в **gitignored** и содержит значения экземпляра (хост, бренд, репозиторий,
токены, провайдеры). Версионируемая структура принадлежит `site.model.yml` (см. ниже).

## Быстрый старт

```bash
git clone <url-репозитория>
cd bakery-gradle

./gradlew tasks                       # build потребителя разрешает опубликованный плагин
./gradlew bake                        # рендерит демо-сайт через JBake
./gradlew serve                       # локально подаёт собранный сайт (порт 8820)
```

Чтобы использовать локальную сборку плагина вместо опубликованной версии:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Использование плагина в build-скрипте

`settings.gradle.kts` разрешает плагин из стандартных репозиториев (`mavenLocal()` даёт
приоритет локально опубликованной сборке):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` применяет плагин и указывает на YAML-конфигурацию:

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

`configPath` также может задаваться в `gradle.properties` (`bakery.config.path=site.yml`)
или из командной строки (`-Pbakery.config.path=site.yml`). Если `configPath` отсутствует,
файл не найден или невалиден, плагин переходит в **режим scaffold-only**:
доступны `generateSite`, `generateSiteFromIntention` и `deployProfile`. Все остальные пути
`site.yml` (`bake.srcPath`, `pushPage.from`, `pushMaquette.from`, `pushProfile.from`)
разрешаются относительно каталога файла конфигурации.

## YAML-конфигурация — `site.yml`

Секции верхнего уровня необязательны: сайт включает только то, что объявляет. Секреты
хранятся здесь (файл в gitignored) и маскируются в логах и отчётах.

### Сборка и деплой

```yaml
bake:
  srcPath: "site"          # корень исходников JBake (content, templates, assets)
  destDirPath: "bake"      # выход сборки, относительно каталога build
  cname: ""                # CNAME, записываемый в payload Pages

pushPage:                  # деплой на GitHub Pages (git push, JGit)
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

pushMaquette:              # опционально: пуш UI-макета
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # опционально: пуш файлов профиля (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # опционально: публикует исходники сайта + CI-зеркало в другой репозиторий
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### Язык и i18n

```yaml
language: "fr"             # активный язык-эталон
supportedLanguages: [fr, en, ar]   # опциональное ограничение (каталог N0: 22 языка)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # пусто = каталог N0
  dictionaries: []         # режим client: пути i18n*.js (автоопределение по соглашению)
```

- `baked` — дерево вариантов на язык под `{bake}/i18n/{lang}/`, каждый собирается
  со своим head, бандлом Pagefind и переключателем языка.
- `client` — одно дерево + JS-словари, переключаемые во время выполнения, с
  покрытием ключей и паритетом публикации.
- `none` — одноязычный сайт.
- `auto` (по умолчанию) — решение по раскладке (варианты → `baked`, словари →
  `client`, ничего → `none`). Явный режим, противоречащий дереву, — ошибка
  конфигурации (`verifyConfigurationMapping`).

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: вставляет canonical, hreflang, OG, Twitter, JSON-LD
  siteName: "<имя сайта>"
  brand: "<бренд>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<автор>"
    url: "https://example.org/about/"
    jobTitle: "<должность>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # opt-in дополнительная цель (API прямой загрузки)
  siteId: "<site-id>"      # никогда не секрет
  tokenEnv: NETLIFY_AUTH_TOKEN   # ИМЯ переменной окружения, никогда не значение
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

dns:                       # opt-in провижининг OVH (по умолчанию dry-run)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### Изображения статей, безопасность формы, chrome сайта

```yaml
images:                    # opt-in AI-карточки статей / og:image (цепочка провайдеров)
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
  # учётные данные провайдеров — ИМЕНА переменных окружения
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — никогда не инлайн-значения

contact:                   # opt-in усиление формы обратной связи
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

Унаследованные секции `firebase`, `googleForms`, `firebaseAuth`, `comments`, `analytics`,
`newsletter` и `ollama` поддерживаются в той же форме (см. `SiteConfiguration.kt`).
`ollama` содержит endpoint/модель LLM для задач перевода; DSL `bakery { ia { … } }` —
предпочтительная точка входа.

## Data-free структура сайта — `site.model.yml`

Сайт может версионировать **контракт структуры** рядом со своим gitignored `site.yml`.
Модель не содержит ни прозы, ни секретов: значения идентичности — это `{{placeholders}}`,
разрешаемые из `site.yml` во время выполнения. Парсинг строгий — неизвестный ключ
приводит к явной ошибке.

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

Опциональные блоки:

- `subsite: { id, mount, parent }` — подсайт, смонтированный под путём (например,
  документация под `/magic-stick/`), — это **экземпляр** существующего режима, а не новый режим.
- `appearance:` — объявляет проходы оформления (подпись контакта, область Pagefind,
  подключение поиска, hreflang, переключатель языка, chrome заголовка, поверхности chrome,
  SEO sitemap/robots). Метки, слоты, якоря и маркеры — данные сайта.
- `deployment:` — политика аудита деплоя и baseline артефактов/диаграмм/покрытия языков,
  потребляемые `verifyDeployedSite`.
- `pos:` — только для `mode: pos`; содержит данные точки продаж (цены, обучения,
  workflow, brand book, контракты Firebase/Firestore), валидируемые fail-fast.

Задачи структуры (не требуют `site.yml`):

| Задача | Назначение |
|--------|-----------|
| `generateSite -Pstructure=<mode>` | Детерминированный scaffold из режима (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | Выводит `site.model.yml` из сайта (пути + `jbake.properties`, никогда тела контента и не `site.yml`) |
| `verifySiteStructure` | Контрактная проверка: каталоги, шаблоны, контент, раскладка i18n, монтирование подсайта, приватность |
| `applySiteAppearance` | Применяет проходы оформления, объявленные в `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | Отпечаток собранного дерева и ошибка при структурном дрейфе (роли/слоты, никогда проза) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | Проверяет собранные варианты и диаграммы относительно эталонного дерева |
| `verifyDeployedSite` / `reportDeployedSite` | Аудит развёрнутого артефакта по политике `deployment:` и baseline |

Полезные свойства: `-PsiteStructureRoot=<dir>` (по умолчанию `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`.

## Повседневные команды

```bash
./gradlew generateSite -Pstructure=pos            # детерминированный scaffold
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # эталонное дерево JBake
./gradlew bakeVariants                            # каждый публикуемый i18n-вариант
./gradlew pagefind                                # индекс полнотекстового поиска
./gradlew serve                                   # локальный статический сервер (порт 8820, -PservePort)
./gradlew publishSite                             # bake (+ варианты, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # все настроенные цели (Pages + Netlify)
```

Полный каталог задач (перевод i18n, обслуживание и повторное открытие вариантов, аудиты,
изображения, Netlify, DNS) и все свойства `-P` описаны в
[руководстве по плагину](../bakery-plugin/README.md).

## Предварительные требования

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (wrapper поставляется в каждом потребителе)
- **Node.js** 26 (Pagefind, Playwright, через Gradle Node plugin `7.1.0`)
- **Ollama** для перевода и авторинга — ротация `11437–11465`; `11435–11436` запрещены;
  `11434` зарезервирован (только явный dogfooding). Разрешённые модели:
  `gpt-oss:120b-cloud`, `gemma4:31b-cloud`, `deepseek-v4.1-flash:cloud`. CI использует
  выделенные порты `11466–11467` с `qwen3:0.6b`.

## Устранение неполадок

| Симптом | Решение |
|---------|---------|
| `configPath is not set` | Задать `bakery { configPath = "site.yml" }`, `bakery.config.path` в `gradle.properties` или `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | Исправить YAML; плагин переходит в scaffold-only |
| `Unknown site structure '<mode>'` | Использовать `basic`, `blog`, `personal-brand`, `pos` или `software-lib` |
| `i18n.mode=baked requires a variants tree` | Создать `{bake}/i18n/{lang}/` или использовать `mode: auto` |
| `missing toc-title label` | Предоставить файл данных сайта через `-PvariantTocTitleLabels=<file.properties>` |
| Нет токена Netlify | Экспортировать переменную окружения, указанную в `netlify.tokenEnv` |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Нет Chromium Playwright | `./gradlew installPlaywright` |
| Push gh-pages отклонён | Проверить credentials JGit и `pushPage` в `site.yml` |

См. [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) для управления и
[`bakery-plugin/README.md`](../bakery-plugin/README.md) для руководства по запуску задач
и внутренностей плагина.

## Лицензия

Apache License 2.0 — см. [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE).

---

_Часть экосистемы CCCP Education — `groupId: education.cccp`._
