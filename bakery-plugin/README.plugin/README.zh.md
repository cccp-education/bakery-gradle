<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — 插件指南

> Gradle 插件 `bakery-plugin` 的任务运行器指南与内部说明 —— 每项任务、其配置、发布通道与模块布局。构建脚本配置与消费者 YAML 示例见[根 README](../../README.md)。

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![覆盖率](https://img.shields.io/static/v1?label=%E8%A6%86%E7%9B%96%E7%8E%87&message=%E2%89%A585%25&color=green)]()
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../LICENCE)

- **版本**：`0.0.85` · **Group**：`education.cccp` · **插件 ID**：`education.cccp.bakery`
- **Toolchain**：Java 25 · Kotlin 2.5.0 · Gradle 9.9.4 · conventions `education.cccp.build.*` 0.0.32
- **发布**：Maven Central（nmcp）**与** Gradle Plugin Portal（`publishPlugins`）—— 同一提交、标签 `vX.Y.Z`
- **Build**：`./gradlew build` · **Tests**：`./gradlew check` · **覆盖率门禁**：`koverThresholdCheck`（≥ 85 %）

🌐 语言：[English](../README.md) | **中文** | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## 应用插件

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

具有有效 `configPath` 时注册完整流水线；缺失该配置（或文件缺失/无效）时插件进入
**scaffold-only 模式**（`generateSite`、`generateSiteFromIntention`、`deployProfile`）。
结构、外观、烘焙校验与变体维护任务**无条件**注册：它们从不要求 `site.yml`，由站点提供数据。

命令行：`./gradlew <任务>` —— 使用 `-P<属性>=<值>` 传入各节列出的属性。
`gradle.properties` 支持 `bakery.config.path=site.yml`。

## 通过 runner-gradle（N3）消费

[`runner-gradle`](../../../runner-gradle) 是 workspace 的轻量编排器（N3），它应用已发布
插件并每次指向一个站点。站点仓库是 **data-only**（`site.yml`、`site.model.yml`、
`jbake/`、`maquette/`）——它自身没有 Gradle 构建。runner 通过已发布的 workspace 目录
（`ws.plugins.bakery`）解析插件，并为 `-PsiteName` 指定的站点接入配置：

- `-PsiteName=<domain>`（必填）——选择站点；配置路径变为
  `$OFFICE_PATH/sites/<domain>/site.yml`（`OFFICE_PATH` 默认 `~/workspace/office`）。
- `-Pchannel=central|jitpack` —— 用于目录/插件解析的发布通道（默认 `central`）。
- 所有 bakery `-P` 属性原样透传（`-Pstructure=…`、`-PsiteStructureRoot=…`、
  `-PvariantLanguages=…`、`-PvariantTocTitleLabels=…` 等）。
- 可选 LLM 转发：`-PllmSingleEndpoint=<url>`（配合 `-PllmModel=<name>`）设置显式
  `ia { }` 端点，`-PllmPlantumlModel=<name>` 指定图表模型，
  `-PiaParseRepairEnabled=true` 启用辅助解析修复。

在 `runner-gradle/` 中运行：

```bash
./gradlew -PsiteName=talaria verifySiteStructure
./gradlew -PsiteName=talaria bake
./gradlew -PsiteName=talaria serve
./gradlew -PsiteName=talaria publishSite
./gradlew -PsiteName=talaria scanVariantDefects
```

runner 固定 workspace 目录/BOM，使每个经 N3 烘焙的站点解析到同一个已发布插件和同一组
依赖。直接消费者构建（[根 README](../../README.md) 示例）自行应用插件；两条路径执行
相同的任务，遵循相同的 `site.yml` / `site.model.yml` 契约。

## 任务目录

### 生命周期与交付

| 任务 | 分组 | 作用 |
|------|------|------|
| `bake` | — | JBake 参考渲染 |
| `bakeVariants` | transform | 用支持图表的引擎烘焙每个可部署的 `i18n/{lang}/` 变体 |
| `pagefind` | transform | 用 Pagefind 为烘焙树建索引（按语言） |
| `validateSearchIndex` | validate | 守卫：每个登台语言都有非空索引 |
| `serve` | info | 烘焙树静态服务器（参考 + 变体）。`-PservePort`（默认 `8820`） |
| `publishSite` | publish | 聚合：`bake` + `deploySite` + `accessibilityAudit` |
| `deploySite` / `deployMaquette` / `deployProfile` | deploy | 用 JGit 推送烘焙树 / UI 原型 / profile 文件 |
| `pushCiMirror` | deploy | 发布站点源码 + CI 镜像覆盖层（`pushCiMirror`） |
| `deployNetlify` | deploy | 直传到 Netlify（digest-aware，支持 `dryRun`） |
| `publishSiteNetlify` | publish | `bake` + `deployNetlify` + `accessibilityAudit` |
| `publishSiteAll` | publish | 所有已配置目标（Pages + Netlify） |
| `generateNetlifyToml` | deploy | 写出 `netlify.toml`、`_headers`、`_redirects`（仅 opt-in 输出） |
| `provisionDns` | deploy | 按 `dns:` 区段核对 OVH DNS 记录（默认 dry-run） |

### 站点结构与 data-only 校验

| 任务 | 分组 | 契约与配置 |
|------|------|-----------|
| `generateSite` | generate | 确定性脚手架。`-Pstructure=basic\|blog\|personal-brand\|pos\|software-lib` |
| `captureSiteStructure` | — | 从路径与 `jbake.properties` 派生 `site.model.yml`（绝不读正文与 `site.yml`） |
| `verifySiteStructure` | — | 结构契约守卫。`-PsiteStructureRoot`（`.`）、`-PsiteStructureModel`（`<root>/site.model.yml`）、`-PsiteStructureForbiddenTerms`（CSV） |
| `applySiteAppearance` | — | 执行 `appearance:` 中声明的外观通道 |
| `captureBakedStructure` / `compareBakedSite` | verification | 结构 golden 清单与漂移守卫。`-PbakeDir`（`build/bake`）、`-PbakedStructureGolden` |
| `verifyBakedVariants` / `verifyBakedDiagrams` | — | 校验烘焙变体与图表。`-PverifyBakeDir`、`-PverifyReferenceDir`、`-PverifyLanguages`（CSV）、`-PverifyBaselineFile` |
| `verifyDeployedSite` / `reportDeployedSite` | — | 按 `deployment:` 审计部署产物。`-PsiteStructureRoot`、`-PsiteStructureModel`、`-PdeployedSiteReportDir`、`-PdeployedSiteWriteBaseline=true` |

### 内容与 i18n

| 任务 | 分组 | 作用 |
|------|------|------|
| `generateSiteFromIntention` / `generateArticle` / `generateTheme` | generate | 根据 DSL 意图由 LLM 辅助生成脚手架、文章与主题 |
| `generateArticleImages` | generate | 通过 provider 链生成文章卡片 / `og:image`（opt-in，按清单缓存） |
| `migrateToI18n` | transform | 将模板迁移到 `i18n/{lang}/`，提取消息（`i18nMigration {}`） |
| `migrateContentI18n` | transform | 经 `document-gradle` 增量翻译文章（`contentI18nMigration {}`），block-aware，`PENDING` 块重试 |
| `translateTemplates` / `materializeTemplates` | transform | 本地化模板；从冻结 bundle 物化可部署树（零 LLM） |
| `translateI18nClient` | transform | JS 字典增量翻译（`i18nClient {}`），支持嵌套目录 |
| `injectLangSwitch` / `injectSeo` / `localizeSeoHead` | transform | 同页语言选择器、SEO chrome、按变体本地化的 `<head>` |
| `injectRtlDirection` | transform | 为已翻译文章添加 `:jbake-lang:` 与 RTL（`ar`、`ur`、`fa`） |
| `scaffoldContactSec` | transform | 加固的联系表单脚手架（Turnstile、rate limit、honeypot、PoW） |
| `generatePivotYaml` | transform | 将 AsciiDoc 文件转为 YAML pivot（结构/内容分离） |

LLM 响应质量守卫：拒绝或推理泄露视为翻译失败，绝不写入文件（`LlmResponseQuality`）。
`ia {}` 选项：`baseUrl`、`modelName`、`timeout`、`enabled`、
`plantumlModelName`（图表专用模型）、`parseRepairEnabled`（opt-in 解析修复辅助）。

### 变体维护与重开（确定性，无 LLM）

| 任务对 | 判定 |
|--------|------|
| `scanVariantDefects` / `repairVariantDefects` | 结构 frontmatter、PlantUML 标签、toc macro、表格选项、LLM 哨兵 |
| `scanCorruptedTranslations` / `purgeCorruptedTranslations` | 文章**与**模板中的参考泄露 / 模型哨兵 |
| `scanFrozenProse` / `reopenFrozenProse` | 仍为逐字参考 prose 的文章 |
| `scanBrokenDiagrams` / `reopenBrokenDiagrams` | 引号 PlantUML 标签中的裸换行（块级精准重试） |
| `scanRefusals` / `reopenRefusals` | LLM 拒绝（结构对齐时按块处理） |
| `scanIncompleteDiagrams` / `reopenIncompleteDiagrams` | 图表仍为参考语言；发散文章被中和 |
| `reportConvergence` | 按语言收敛报告（`build/bakery/convergence-report.adoc`） |

配置：`-PvariantBakeRoot`（`jbake`）、`-PvariantLanguages`（CSV，默认每个变体）、
`-PreferenceLanguage`（`fr`）、`-PvariantTocTitleLabels`（`i18n/toc-title-labels.properties`）、
`-PconvergenceSiteName`。报告写入 `build/bakery/*.txt`；每次写入均为 delta-only（墨水经济律）。
缺少 `toc-title` 标签会以可操作消息失败。

### 审计与校验

| 任务 | 分组 | 作用 |
|------|------|------|
| `accessibilityAudit` | audit | 烘焙站点 WCAG/RGAA 审计（JSON/ASCII）—— `a11y {}` DSL |
| `validateFirebaseConfig` | validate | Firebase 配置一致性 |
| `verifyConfigurationMapping` | verification | YAML → `SiteConfiguration` 映射、密钥掩码、i18n 模式一致性 |
| `collectSiteConfig` | collect | 初始化 Bakery 配置 |
| `collectSiteContext` | collect | 站点上下文 → `build/bakery/metadata.json` |
| `collectAugmentedContext` | collect | 增强上下文（隔离 + 富化 + 预算）→ `build/bakery/augmented-context.json` |
| `installPlaywright` | verification | 为 E2E 安装 Chromium |

## DSL 参考 —— `bakery { … }`

顶层属性：`configPath`、`sitesBaseDir`、`siteName`、`siteType`（`blog`/`basic`）、
`language`、`supportedLanguages`。子块：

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

翻译意图默认 `dryRun = true`：意外调用绝不会触发计费 LLM。`-P` 覆盖对应这些字段
（`contentI18nSource`、`contentI18nOutput`、`contentI18nTargetLangs`、
`contentI18nDryRun`、`i18nClientSource`、`i18nClientTargetLangs`、
`materializeSourceLang`、`templateSourceLang`、`templateTargetLangs` 等）。

## 站点结构（data-free 模式）

**模式**位于 `src/main/resources/site-<mode>/`（jbake.properties、演示内容、参数化模板、
带 placeholder 的 `site.model.yml`、资源）。**实例**在其 gitignored `site.yml` 旁版本化
data-free `site.model.yml`（模式、身份 placeholder、sections、模板、chrome 插槽、i18n 形态、
guards，以及可选 `subsite`、`appearance`、`deployment`、`pos`）。

| 模式 | 典型形态 |
|------|----------|
| `basic` | 最小站点（index、about、contact） |
| `blog` | 含文章、标签、归档的博客 |
| `personal-brand` | 含博客、sections 与 chrome guards 的个人站点 |
| `pos` | 销售点站点：catalog、offer、checkout、payment-return、legal、contact；`pos:` 数据块 |
| `software-lib` | 软件库/文档站点；支持子站点挂载 |

子站点（例如挂载在 `/magic-stick/` 下的文档站）是 `software-lib` 的**实例覆盖**
（`subsite { id, mount, parent }`），不是新模式。脚手架资源受隐私守卫保护
（`SiteStructurePrivacyGuard`），`captureSiteStructure` 从不读取内容正文或 `site.yml`。

## 变体维护报告与配置

所有维护/重开任务遵循变体布局（`VariantLayout`）：`referenceContent`、`blog`、
`blockChecksums`、`{bake}/i18n/{lang}/` 下的变体。规则由数据驱动（标签来自站点
`toc-title-labels.properties`，参考语言与烘焙根来自属性），因此同一插件服务单语、
baked-i18n 与 client-i18n 站点。

## 版本与通道

- 插件自身版本派生自已发布的 workspace 目录（`ws.versions.bakery.plugin`）；
  `-Pversion` 可在 tag-driven 构建中覆盖。
- `-Pchannel=central`（默认）经 Maven Central 解析 `education.cccp:*`，并发布到
  Central + Plugin Portal。`-Pchannel=jitpack` 是遗留投影，默认禁用（绝不与 Central 坐标混用）。
- 只有当版本在通道上存在时才算**已发布**；派生版本不是 release
  （由 `BakeryPluginPublicationTest` 守卫）。

## N0 契约（MEMPHIS）

契约从 `education.cccp:workspace-catalog`（版本单一来源）解析，经由 `ws` 目录 /
BOM platform 消费：

| 契约 | 提供 |
|------|------|
| `agent-contracts` | Epic, UserStory, GradleTask, AgentState |
| `codebase-contracts` | ContextChannel, ChannelBudget, CompositeContext |
| `i18n-contracts` | SupportedLanguage, LanguageCatalog（22 种语言）, I18nConfig, LocaleResolver, MessageBundle |
| `ocr-contracts` | OcrEngine, OcrRequest, OcrResult |
| `plantuml-contracts` | 图表归属 / 翻译端口 |
| `pipeline-contracts`, `runtime-contracts`, `llm-pool-contracts` | release notes, runtime 会话契约, LLM 池 |

## 关键依赖

- **JBake** `2.7.0` + `jbake-gradle-plugin` `5.5.0` — 静态站点引擎
- **Thymeleaf** `3.0.14.RELEASE` — 模板渲染测试
- **JGit** `7.8.0`（core + ssh + archive）+ **xz** `1.12` — gh-pages 部署
- **AsciidoctorJ Diagram** `3.2.1` + PlantUML `1.2026.2` — 图表
- **LangChain4j** `1.22.0` + Ollama — LLM 服务（意图、翻译）
- **Arrow-kt** `2.3.0` — 函数式核心（Either/NonEmptyList）于 seam
- **Rome** `2.1.0` — RSS 解析
- **Gradle Node 插件** `7.1.0`（Node 26）— Pagefind + Playwright
- **Playwright** `1.52.0` — E2E
- **Jackson** `2.21.2`（kotlin + yaml）— YAML/JSON
- **Mockito** `6.2.3` / `5.23.0`、**AssertJ** `3.27.7`、**JUnit Platform** `1.14.3`、
  **Cucumber** `7.34.3`、**Kover** `0.9.8`

## 模块布局

```
bakery-plugin/
├── src/main/kotlin/bakery/
│   ├── BakeryPlugin.kt              # 入口 — 注册任务（结构/校验/维护无条件，其余 afterEvaluate）
│   ├── BakeryExtension.kt           # DSL（configPath, ia, theme, a11y, netlify, images, 意图…）
│   ├── BakeryConstants.kt           # 任务分组与共享语言目录
│   ├── SiteConfiguration.kt         # site.yml 模型（bake, push*, firebase, seo, netlify, dns, images, i18n, contact…）
│   ├── SiteTaskRegistrar.kt         # bake, generateSite, pagefind, serve, validateSearchIndex, collectSiteConfig
│   ├── ContentTaskRegistrar.kt      # generate*, migrate*, translate*, inject*, materialize*, scaffoldContactSec, bakeVariants
│   ├── DeployTaskRegistrar.kt       # deploySite/Maquette/Profile, pushCiMirror, publishSite
│   ├── LensTaskRegistrar.kt         # collectSiteContext / collectAugmentedContext
│   ├── DnsTaskRegistrar.kt          # provisionDns (OVH)
│   ├── site/structure/              # data-free 模式：模型、校验器、捕获、验证、隐私守卫、任务
│   ├── site/appearance/             # applySiteAppearance（chrome、pagefind scope、search wiring、hreflang、langswitch、seo）
│   ├── site/golden/                 # captureBakedStructure / compareBakedSite
│   ├── site/deploy/                 # verifyDeployedSite / reportDeployedSite
│   ├── verify/                      # verifyBakedVariants / verifyBakedDiagrams
│   ├── pos/                         # 销售点模型（PosSpec、校验器、brand/commerce/firebase specs）
│   ├── i18n/
│   │   ├── repair/                  # 确定性修复 + VariantMaintenanceTaskRegistrar
│   │   ├── variant/                 # VariantLayout, VariantWorkState, VariantDeployability, bakeVariants, 收敛报告
│   │   │   └── reopen/              # FrozenProseReopener, BrokenDiagramReopener, RefusalReopener, IncompleteDiagramReopener
│   │   ├── audit/                   # ArtifactIntegrity, ChromeContract, LanguageCoverageAuditor, DraftExclusionAudit, ReferenceLanguageAudit, RefusalCatalog
│   │   ├── client/                  # client i18n（字典、key/覆盖/模板/目录审计）
│   │   ├── shared/                  # LabelCatalogReader
│   │   └── model/                   # I18nMode, SiteModel, SiteModelResolver
│   ├── seo/ search/ langswitch/     # hreflang/canonical、Pagefind 接线/范围、page-aware switcher + reachability
│   ├── image/                       # provider 链（Cloudflare FLUX, HuggingFace, Gemini, Qwen-Image, Pollinations）
│   ├── netlify/                     # 附加部署目标（planner、API 客户端、toml）
│   ├── a11y/                        # WCAG/RGAA 审计（规则、对比度、DSL）
│   ├── llm/                         # LlmService / Ollama 池，IaConfig
│   ├── article/ theme/ scaffold/    # 意图 DSL
│   ├── contact/ dns/ tree/ pivot/ serve/ # 联系加固、OVH 客户端、站点树、pivot、静态服务器
│   └── util/                        # Slugify, JsonEscape, analytics/firebase/forms DSL
├── src/functionalTest/kotlin/       # Gradle TestKit 功能测试（CI 中分片 A–F）
├── src/e2eTest/kotlin/              # Playwright E2E
├── src/test/{kotlin,features,scenarios}  # JUnit 5 + Cucumber BDD（CI 中 8 个 BDD 分片）
└── gradle/libs.versions.toml        # 本地目录（self 版本 + 通道投影）
```

## CI

- `test.yml` 运行 `ci/run.sh test`（unit）+ **8 个 BDD 分片** + **6 个 functional 分片**
  + POS fixture 作业 + Node + E2E + 合并的 Kover 覆盖率作业；分片覆盖率与 lint 守卫
  从构建脚本派生（`BakeryCucumberShardCoverageTest`）。
- Lint：`ktlintCheck` 使用**空** baseline；任何违规都是真实失败。
- 本地规则：**本地编译/烘焙，测试在 CI**；红色 CI 是唯一证明。

## LLM endpoint

翻译与写作任务使用 Ollama 兼容端点，通过 `bakery { ia { baseUrl, modelName, timeout, enabled } }`
配置（Ollama 默认端点为 `http://localhost:11434`）。模型选择与凭证属于实例级配置，
不进入仓库。

## 部署目标（Pages + Netlify）

`deploySite`（git push，由 GitHub Pages 提供）不变。Netlify 是**附加**目标：
没有 `netlify:` 区段的站点不会看到任何新任务。

```yaml
# site.yml — 可选
netlify:
  siteId: "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"   # 永远不是密钥
  tokenEnv: NETLIFY_AUTH_TOKEN                      # 环境变量名
  deploy:
    exclude: ["**/*.bak"]
    message: "bakery deploy"
    force: false
    dryRun: false
  verifyUrl: "https://example.org/"                 # 可选 live smoke
  toml:
    enabled: false                                  # netlify.toml + _headers/_redirects
```

规则：
- payload 是**共享**的：`build/<bake.destDirPath>` 在 `deploySite` 后存活（只删除临时
  Git 仓库），因此两个目标交付同一棵树。
- `CNAME`、`**/*.bak` 与任何 `.git` 目录绝不属于 Netlify payload。
- 级联：CLI（`-Pbakery.netlify.*`）> `gradle.properties` > DSL > `site.yml` > 默认值；
  令牌是环境变量**名**，绝不是值。

## 构建、测试与发布

```bash
./gradlew build                                   # compile + unit + functional + BDD
./gradlew test                                    # JUnit 5 单元测试
./gradlew functionalTest                          # Gradle TestKit 功能测试
./gradlew cucumberTest                            # Cucumber BDD
./gradlew e2eTest                                 # Playwright E2E（安装 Chromium）
./gradlew check                                   # functional + cucumber + kover（≥ 85 %）
./gradlew publishToMavenLocal -Pchannel=central   # 本地发布
./gradlew publishAggregationToCentralPortal -Pchannel=central   # Maven Central
./gradlew publishPlugins -Pchannel=central        # Gradle Plugin Portal
```

## 许可证

Apache License 2.0 —— 见 [`LICENCE`](../LICENCE)。

---

_CCCP Education 生态系统的一部分 —— `groupId: education.cccp`._
