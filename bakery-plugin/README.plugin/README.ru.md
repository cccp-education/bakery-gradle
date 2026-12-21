<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — Руководство по плагину

> Руководство по запуску задач и внутренностям Gradle-плагина `bakery-plugin` — каждая задача, её конфигурация, каналы публикации и организация модулей. Настройка build-скрипта и YAML-пример потребителя — в [корневом README](../../README.md).

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![Покрытие](https://img.shields.io/static/v1?label=%D0%BF%D0%BE%D0%BA%D1%80%D1%8B%D1%82%D0%B8%D0%B5&message=%E2%89%A585%25&color=green)]()
[![Лицензия](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=%D0%9B%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F)](../LICENCE)

- **Версия**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **Публикация**: Maven Central (nmcp) **и** Gradle Plugin Portal (`publishPlugins`) — один коммит, тег `vX.Y.Z`
- **Build**: `./gradlew build` · **Tests**: `./gradlew check` · **Порог покрытия**: `koverThresholdCheck` (≥ 85 %)

🌐 Языки: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | **Русский** | [اردو](README.ur.md)

---

## Применение плагина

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

С валидным `configPath` регистрируется полный pipeline; без него (или если файл
отсутствует/невалиден) плагин входит в **режим scaffold-only** (`generateSite`,
`generateSiteFromIntention`, `deployProfile`). Задачи структуры, оформления, проверки
сборки и обслуживания вариантов регистрируются **безусловно**: они никогда не требуют
`site.yml`, сайт поставляет свои данные.

Командная строка: `./gradlew <задача>` — добавляйте `-P<свойство>=<значение>` для свойств,
перечисленных в разделах. `gradle.properties` учитывается для `bakery.config.path=site.yml`.

## Использование через runner-gradle (N3)

[`runner-gradle`](../../../runner-gradle) — тонкий оркестратор workspace (N3), который
применяет опубликованный плагин и нацеливает его на один сайт за раз. Репозиторий сайта
— **data-only** (`site.yml`, `site.model.yml`, `jbake/`, `maquette/`): собственной
Gradle-сборки у него нет. Runner разрешает плагин через опубликованный workspace-каталог
(`ws.plugins.bakery`) и подключает конфигурацию сайта, указанного в `-PsiteName`:

- `-PsiteName=<domain>` (обязательно) — выбор сайта; путь конфигурации становится
  `$OFFICE_PATH/sites/<domain>/site.yml` (`OFFICE_PATH` по умолчанию `~/workspace/office`).
- `-Pchannel=central|jitpack` — канал публикации для разрешения каталога/плагина
  (по умолчанию `central`).
- Любое свойство bakery `-P` проходит без изменений (`-Pstructure=…`,
  `-PsiteStructureRoot=…`, `-PvariantLanguages=…`, `-PvariantTocTitleLabels=…`, …).
- Опциональный проброс LLM: `-PllmSingleEndpoint=<url>` (с `-PllmModel=<name>`) задаёт
  явный endpoint `ia { }`, `-PllmPlantumlModel=<name>` направляет модель диаграмм, а
  `-PiaParseRepairEnabled=true` включает ассистированный ремонт парсинга.

Из `runner-gradle/`:

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

Runner фиксирует workspace-каталог/BOM, чтобы каждый сайт, собранный через N3, разрешал
тот же опубликованный плагин и тот же набор зависимостей. Прямой build потребителя (пример
в [корневом README](../../README.md)) применяет плагин самостоятельно; оба пути используют
одни и те же задачи и один контракт `site.yml` / `site.model.yml`.

## Каталог задач

### Жизненный цикл и доставка

| Задача | Группа | Что делает |
|--------|--------|------------|
| `bake` | — | Эталонная сборка JBake |
| `bakeVariants` | transform | Собирает каждый публикуемый вариант `i18n/{lang}/` движком с поддержкой диаграмм |
| `pagefind` | transform | Индексирует собранное дерево через Pagefind (по языку) |
| `validateSearchIndex` | validate | Guard: один непустой индекс на каждый выставленный язык |
| `serve` | info | Статический сервер собранного дерева (эталон + варианты). `-PservePort` (по умолчанию `8820`) |
| `publishSite` | publish | Агрегат: `bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | JGit push собранного дерева / макета / файлов профиля |
| `pushCiMirror` | deploy | Публикует исходники сайта + CI-зеркало (`pushCiMirror`) |
| `deployNetlify` | deploy | Деплой прямой загрузкой в Netlify (digest-aware, доступен `dryRun`) |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | Все настроенные цели (Pages + Netlify) |
| `generateNetlifyToml` | deploy | Пишет `netlify.toml`, `_headers`, `_redirects` (только opt-in вывод) |
| `provisionDns` | deploy | Сверяет DNS-записи OVH с секцией `dns:` (по умолчанию dry-run) |

### Структуры сайта и data-only проверка

| Задача | Группа | Контракт и конфигурация |
|--------|--------|-------------------------|
| `generateSite` | generate | Детерминированный scaffold. `-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | Выводит `site.model.yml` из путей и `jbake.properties` (никогда тела и не `site.yml`) |
| `verifySiteStructure` | — | Контрактная проверка структуры. `-PsiteStructureRoot` (`.`), `-PsiteStructureModel` (`<root>/site.model.yml`), `-PsiteStructureForbiddenTerms` (CSV) |
| `applySiteAppearance` | — | Выполняет проходы оформления из `appearance:` |
| `captureBakedStructure` / `compareBakedSite` | verification | Структурный golden-манифест и guard дрейфа. `-PbakeDir` (`build/bake`), `-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | Проверяет собранные варианты и диаграммы. `-PverifyBakeDir`, `-PverifyReferenceDir`, `-PverifyLanguages` (CSV), `-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | Аудит развёрнутого артефакта по `deployment:`. `-PsiteStructureRoot`, `-PsiteStructureModel`, `-PdeployedSiteReportDir`, `-PdeployedSiteWriteBaseline=true` |

### Контент и i18n

| Задача | Группа | Что делает |
|--------|--------|------------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | LLM-ассистированные scaffold, статья и тема из намерений DSL |
| `generateArticleImages` | generate | Карточки статей / `og:image` из цепочки провайдеров (opt-in, кэш по манифесту) |
| `migrateToI18n` | transform | Переносит шаблоны в `i18n/{lang}/`, извлекает сообщения (`i18nMigration {}`) |
| `migrateContentI18n` | transform | Дельта-перевод статей через `document-gradle` (`contentI18nMigration {}`), block-aware, retry блоков `PENDING` |
| `translateTemplates` / `materializeTemplates` | transform | Локализует шаблоны; материализует развёртываемое дерево из замороженного бандла (без LLM) |
| `translateI18nClient` | transform | Дельта-перевод JS-словарей (`i18nClient {}`), поддержка вложенных каталогов |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | Переключатель языка same-page, SEO chrome, локализованный `<head>` на вариант |
| `injectRtlDirection` | transform | Добавляет `:jbake-lang:` и RTL (`ar`, `ur`, `fa`) переведённым статьям |
| `scaffoldContactSec` | transform | Усиленный scaffold формы обратной связи (Turnstile, rate limit, honeypot, PoW) |
| `generatePivotYaml` | transform | Преобразует AsciiDoc-файл в YAML-пивот (разделение структуры/контента) |

Guard качества LLM-ответов: отказ или утечка рассуждений — это ошибка перевода, а не
записанный файл (`LlmResponseQuality`). Опции `ia {}`: `baseUrl`, `modelName`, `timeout`,
`enabled`, `plantumlModelName` (отдельная модель для диаграмм),
`parseRepairEnabled` (opt-in ассистированный ремонт парсинга).

### Обслуживание и повторное открытие вариантов (детерминированно, без LLM)

| Пара задач | Предикат |
|------------|----------|
| `scanVariantDefects` / `repairVariantDefects` | Структурный frontmatter, метка PlantUML, macro toc, опции таблиц, LLM-сентинелы |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | Утечка эталона / сентинел модели в статьях **и** шаблонах |
| `scanFrozenProse` / `reopenFrozenProse` | Эталонная проза всё ещё verbatim |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | Сырой перенос строки в кавычечной метке PlantUML (хирургический retry блока) |
| `scanRefusals` / `reopenRefusals` | Отказ LLM (на уровне блока, когда структура выровнена) |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | Диаграмма всё ещё на языке-эталоне; расходящиеся статьи нейтрализуются |
| `reportConvergence` | Отчёт сходимости по языкам (`build/bakery/convergence-report.adoc`) |

Конфигурация: `-PvariantBakeRoot` (`jbake`), `-PvariantLanguages` (CSV, по умолчанию:
каждый вариант), `-PreferenceLanguage` (`fr`), `-PvariantTocTitleLabels`
(`i18n/toc-title-labels.properties`), `-PconvergenceSiteName`. Отчёты пишутся в
`build/bakery/*.txt`; каждая запись delta-only (закон экономии чернил). Отсутствующая
метка `toc-title` приводит к явной ошибке.

### Аудиты и валидация

| Задача | Группа | Что делает |
|--------|--------|------------|
| `accessibilityAudit` | audit | Аудит WCAG/RGAA собранного сайта (JSON/ASCII) — DSL `a11y {}` |
| `validateFirebaseConfig` | validate | Согласованность конфигурации Firebase |
| `verifyConfigurationMapping` | verification | Маппинг YAML → `SiteConfiguration`, маскирование секретов, согласованность режима i18n |
| `collectSiteConfig` | collect | Инициализация конфигурации Bakery |
| `collectSiteContext` | collect | Контекст сайта → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | Расширенный контекст (сегрегация + обогащение + бюджет) → `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | Устанавливает Chromium для E2E |

## Справочник DSL — `bakery { … }`

Свойства верхнего уровня: `configPath`, `sitesBaseDir`, `siteName`, `siteType`
(`blog`/`basic`), `language`, `supportedLanguages`. Подблоки:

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

`dryRun = true` по умолчанию в намерениях перевода: случайный вызов никогда не обращается
к платной LLM. Переопределения `-P` отражают эти поля (`contentI18nSource`,
`contentI18nOutput`, `contentI18nTargetLangs`, `contentI18nDryRun`, `i18nClientSource`,
`i18nClientTargetLangs`, `materializeSourceLang`, `templateSourceLang`,
`templateTargetLangs`, …).

## Структуры сайта (data-free режимы)

**Режим** живёт в `src/main/resources/site-<mode>/` (jbake.properties, демо-контент,
параметризованные шаблоны, `site.model.yml` с placeholders, assets). **Экземпляр**
версионирует data-free `site.model.yml` (режим, placeholders идентичности, секции,
шаблоны, слоты chrome, форма i18n, guards, опциональные `subsite`, `appearance`,
`deployment`, `pos`) рядом со своим gitignored `site.yml`.

| Режим | Типичная форма |
|-------|----------------|
| `basic` | минимальный сайт (index, about, contact) |
| `blog` | блог со статьями, тегами, архивами |
| `personal-brand` | персональный сайт с блогом, секциями и guards chrome |
| `pos` | сайт точки продаж: каталог, оффер, checkout, payment-return, legal, контакт; блок `pos:` |
| `software-lib` | сайт библиотеки ПО / документации; поддерживает монтирование подсайтов |

Подсайт (например, документация под `/magic-stick/`) — это **overlay экземпляра** режима
`software-lib` (`subsite { id, mount, parent }`), а не новый режим. Ресурсы scaffold
защищены (`SiteStructurePrivacyGuard`), а `captureSiteStructure` никогда не читает тела
контента и не `site.yml`.

## Отчёты и конфигурация обслуживания вариантов

Все задачи обслуживания/повторного открытия соблюдают раскладку вариантов
(`VariantLayout`): `referenceContent`, `blog`, `blockChecksums`, варианты в
`{bake}/i18n/{lang}/`. Правила data-driven (метки из файла
`toc-title-labels.properties` сайта, эталонный язык и корень сборки из свойств), поэтому
один плагин обслуживает одноязычные, baked-i18n и client-i18n сайты.

## Версия и каналы

- Собственная версия плагина выводится из опубликованного workspace-каталога
  (`ws.versions.bakery.plugin`); `-Pversion` переопределяет её для tag-driven сборки.
- `-Pchannel=central` (по умолчанию) разрешает `education.cccp:*` через Maven Central и
  публикует в Central + Plugin Portal. `-Pchannel=jitpack` — устаревшая проекция,
  отключённая по умолчанию (никогда не смешивается с координатами Central).
- Версия считается **опубликованной** только если она есть на канале; выведенная версия
  не является релизом (`BakeryPluginPublicationTest` это гарантирует).

## Контракты N0 (MEMPHIS)

Контракты разрешаются из `education.cccp:workspace-catalog` (единый источник версий) и
потребляются через каталог `ws` / BOM-платформу:

| Контракт | Предоставляет |
|----------|---------------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog (22 языка), I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | владение диаграммами / порт перевода |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, контракт runtime-сессии, пул LLM |

## Ключевые зависимости

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — движок статического сайта
- **Thymeleaf** `3.0.14.RELEASE` — тесты рендеринга шаблонов
- **JGit** `7.8.0` (core + ssh + archive) + **xz** `1.12` — деплой gh-pages
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — диаграммы
- **LangChain4j** `1.22.0` + Ollama — LLM-сервис (намерения, перевод)
- **Arrow-kt** `2.3.0` — функциональное ядро (Either/NonEmptyList) на seams
- **Rome** `2.1.0` — парсинг RSS
- **Gradle Node plugin** `7.1.0` (Node 26) — Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2` (kotlin + yaml) — YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`, **AssertJ** `3.27.7`, **JUnit Platform** `1.14.3`,
  **Cucumber** `7.34.3`, **Kover** `0.9.8`

## Организация модулей

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # точка входа — регистрирует задачи (структура/проверка/обслуживание безусловно, остальное afterEvaluate)
│   ├── BakeryExtension.kt           # DSL (configPath, ia, theme, a11y, netlify, images, намерения…)
│   ├── BakeryConstants.kt           # группы задач и общий каталог языков
│   ├── SiteConfiguration.kt         # модель site.yml (bake, push*, firebase, seo, netlify, dns, images, i18n, contact…)
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free режимы: модель, валидатор, capture, verify, privacy guard, задачи
│   ├── site/appearance/             # applySiteAppearance (chrome, pagefind scope, search wiring, hreflang, langswitch, seo)
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # модель точки продаж (PosSpec, валидатор, specs brand/commerce/firebase)
│   ├── i18n/
│   │   ├── repair/                  # детерминированные ремонты + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, отчёт сходимости
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n (словари, аудиты ключ/покрытие/шаблон/каталог)
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical, подключение/область Pagefind, page-aware switcher + reachability
│   ├── image/                       # цепочка провайдеров (Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations)
│   ├── netlify/                     # дополнительная цель деплоя (planner, API-клиент, toml)
│   ├── a11y/                        # аудит WCAG/RGAA (правила, контраст, DSL)
│   ├── llm/                         # LlmService / пул Ollama, IaConfig
│   ├── article/ theme/ scaffold/    # DSL намерений
│   ├── contact/ dns/ tree/ pivot/ serve/ # усиление контакта, клиент OVH, дерево сайта, пивот, статический сервер
│   └── util/                        # Slugify, JsonEscape, DSL analytics/firebase/forms
├── src/functionalTest/kotlin/       # функциональные тесты Gradle TestKit (шарды A–F в CI)
├── src/e2eTest/kotlin/              # E2E Playwright
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD (8 шардов BDD в CI)
└── gradle/libs.versions.toml        # локальный каталог (self-версия + проекция канала)
```

## CI

- `test.yml` запускает `ci/run.sh test` (unit) + **8 шардов BDD** + **6 шардов
  functional** + job POS-фикстуры + Node + E2E + объединённый job покрытия Kover; guard'ы
  покрытия шардов и lint выводятся из build-скрипта (`BakeryCucumberShardCoverageTest`).
- Lint: `ktlintCheck` с **пустым** baseline; нарушение — реальная ошибка.
- Локальное правило: **компилировать/собирать локально, тесты в CI**; красный CI — единственное доказательство.

## LLM endpoint

Задачи перевода и авторинга используют Ollama-совместимый endpoint, настроенный через
`bakery { ia { baseUrl, modelName, timeout, enabled } }` (endpoint Ollama по умолчанию:
`http://localhost:11434`). Выбор модели и учётные данные — конфигурация экземпляра и не
попадают в репозиторий.

## Цели деплоя (Pages + Netlify)

`deploySite` (git push, обслуживается GitHub Pages) не изменён. Netlify —
**дополнительная** цель: сайт без секции `netlify:` не видит новых задач.

```yaml
# site.yml — опционально
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # никогда не секрет
  tokenEnv: NETLIFY_AUTH_TOKEN                      # ИМЯ переменной окружения
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # опциональный live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

Правила:
- Payload **общий**: `build/<bake.destDirPath>` переживает `deploySite` (удаляется только
  временный Git-репозиторий), поэтому обе цели доставляют одно и то же дерево.
- `CNAME`, `**/*.bak` и любой каталог `.git` никогда не входят в Netlify-payload.
- Каскад: CLI (`-Pbakery.netlify.*`) > `gradle.properties` > DSL > `site.yml` >
  умолчания; токен — **имя** переменной окружения, никогда не значение.

## Build, тесты и публикация

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # юнит-тесты JUnit 5
./gradlew functionalTest                          # функциональные тесты Gradle TestKit
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # E2E Playwright (ставит Chromium)
./gradlew check                                   # functional + cucumber + kover (≥ 85 %)
./gradlew publishToMavenLocal -Pchannel=central   # локальная публикация
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## Лицензия

Apache License 2.0 — см. [`LICENCE`](../LICENCE).

---

_Часть экосистемы CCCP Education — `groupId: education.cccp`._
