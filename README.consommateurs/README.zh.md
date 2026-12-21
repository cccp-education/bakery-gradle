<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — 消费者示例

> 可克隆的 `bakery-gradle` 插件消费者示例 —— 基于 **JBake 2.7.0 + Thymeleaf** 的静态站点生成器的构建脚本配置与 `site.yml` 配置，包含 data-free 站点结构、22 种语言 i18n、确定性变体维护、LLM 辅助写作与多渠道发布。

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../bakery-plugin/LICENCE)

- **插件版本**：`0.0.85` · **Group**：`education.cccp` · **插件 ID**：`education.cccp.bakery`
- **Toolchain**：Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **发布**：Maven Central **与** Gradle Plugin Portal —— 同一提交、标签 `vX.Y.Z`

🌐 语言：[English](../README.md) | **中文** | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | [বাংলা](README.bn.md) | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## 本仓库是什么

本仓库是一个**可直接克隆的消费者示例**：根构建像外部项目一样应用已发布的插件，
并展示预期的 `site.yml` 配置。插件本身位于 [`bakery-plugin/`](../bakery-plugin/README.md)
中的**独立构建**（拥有自己的 wrapper、settings、版本目录、源码、测试与 CI）。
根构建从不编译插件：它消费已发布版本。

```
.
├── build.gradle.kts              # 消费者构建 — 应用 education.cccp.bakery
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # 最小消费者目录（插件版本）
├── site.yml                      # 实例值与密钥（gitignored — 切勿提交）
├── site/                         # JBake 内容、模板与资源（演示站点）
├── maquette/                     # UI 原型与客户端资源
└── bakery-plugin/                # 插件的独立构建（任务运行器指南见其 README）
```

`site.yml` 是 **gitignored**，包含实例值（主机、品牌、仓库、令牌、provider）。
受版本控制的结构属于 `site.model.yml`（见下文）。

## 快速开始

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # 消费者构建解析已发布插件
./gradlew bake                        # 用 JBake 渲染演示站点
./gradlew serve                       # 本地提供烘焙站点（端口 8820）
```

若要改用插件的本地构建而非已发布版本：

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## 在构建脚本中消费插件

`settings.gradle.kts` 从标准仓库解析插件（`mavenLocal()` 让本地发布优先）：

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` 应用插件并指向 YAML 配置：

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

`configPath` 也可来自 `gradle.properties`（`bakery.config.path=site.yml`）或命令行
（`-Pbakery.config.path=site.yml`）。当 `configPath` 缺失、文件不存在或无效时，插件进入
**scaffold-only 模式**：`generateSite`、`generateSiteFromIntention`、`deployProfile` 仍可用。
`site.yml` 中所有其他路径（`bake.srcPath`、`pushPage.from`、`pushMaquette.from`、
`pushProfile.from`）都相对于配置文件所在目录解析。

## YAML 配置 —— `site.yml`

顶层区段均为可选：站点只启用自己声明的部分。密钥放在这里（文件已 gitignored），
在日志与报告中会被掩码。

### 烘焙与部署

```yaml
bake:
  srcPath: "site"          # JBake 源根（content, templates, assets）
  destDirPath: "bake"      # 烘焙输出，相对 build 目录
  cname: ""                # 写入 Pages payload 的 CNAME

pushPage:                  # GitHub Pages 部署（git push, JGit）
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

pushMaquette:              # 可选：推送 UI 原型
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # 可选：推送 profile 文件（README.adoc, …）
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # 可选：把站点源码 + CI 镜像发布到另一仓库
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### 语言与 i18n

```yaml
language: "fr"             # 当前参考语言
supportedLanguages: [fr, en, ar]   # 可选限制（N0 目录：22 种语言）

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # 空 = N0 目录
  dictionaries: []         # client 模式：i18n*.js 路径（按约定自动检测）
```

- `baked` — 每种语言在 `{bake}/i18n/{lang}/` 下有一棵变体树，各自烘焙，
  拥有自己的 head、Pagefind bundle 与语言切换器。
- `client` — 单棵树加运行时切换的 JS 字典，并做 key 覆盖与发布一致性检查。
- `none` — 单语站点。
- `auto`（默认）— 由目录布局决定（变体 → `baked`，字典 → `client`，
  都没有 → `none`）。与目录树矛盾的显式模式是配置错误（`verifyConfigurationMapping`）。

### SEO、Netlify、DNS

```yaml
seo:                       # opt-in：注入 canonical、hreflang、OG、Twitter、JSON-LD
  siteName: "<站点名>"
  brand: "<品牌>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<作者>"
    url: "https://example.org/about/"
    jobTitle: "<职位>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # opt-in 附加目标（直传 API）
  siteId: "<site-id>"      # 永远不是密钥
  tokenEnv: NETLIFY_AUTH_TOKEN   # 环境变量名，不是其值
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

dns:                       # opt-in OVH 配置（默认 dry-run）
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### 文章配图、表单安全、站点 chrome

```yaml
images:                    # opt-in AI 文章卡片 / og:image（provider 链）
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
  # provider 凭证是环境变量名（cloudflareAccountIdEnv, cloudflareTokenEnv,
  # huggingFaceTokenEnv, geminiApiKeyEnv, qwenApiKeyEnv）—— 绝不是内联值

contact:                   # opt-in 联系表单加固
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

旧区段 `firebase`、`googleForms`、`firebaseAuth`、`comments`、`analytics`、`newsletter`
与 `ollama` 仍以相同结构支持（见 `SiteConfiguration.kt`）。`ollama` 承载翻译任务使用的
LLM endpoint/model；`bakery { ia { … } }` DSL 是首选入口。

## Data-free 站点结构 —— `site.model.yml`

站点可以在其 gitignored `site.yml` 旁版本化一份**结构契约**。模型不含 prose 与密钥：
身份值是 `{{placeholders}}`，执行时从 `site.yml` 解析。解析严格 —— 未知键会显式失败。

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

可选块：

- `subsite: { id, mount, parent }` — 挂载在某路径下的子站点（例如 `/magic-stick/`
  下的文档站）是现有模式的**实例**，不是新模式。
- `appearance:` — 声明外观通道（联系图例、Pagefind 范围、搜索接线、hreflang、
  语言切换器、页头 chrome、chrome 表面、sitemap/robots SEO）。标签、插槽、锚点与标记
  都是站点数据。
- `deployment:` — 部署审计策略与 `verifyDeployedSite` 消费的
  工件/图表/语言覆盖基线。
- `pos:` — 仅用于 `mode: pos`；保存销售点数据（价格、课程、工作流、品牌手册、
  Firebase/Firestore 契约），fail-fast 校验。

结构任务（无需 `site.yml`）：

| 任务 | 用途 |
|------|------|
| `generateSite -Pstructure=<mode>` | 从模式确定性生成脚手架（`basic`, `blog`, `personal-brand`, `pos`, `software-lib`） |
| `captureSiteStructure` | 从站点派生 `site.model.yml`（路径 + `jbake.properties`，绝不读正文与 `site.yml`） |
| `verifySiteStructure` | 契约守卫：目录、模板、内容、i18n 布局、子站点挂载、隐私 |
| `applySiteAppearance` | 应用 `appearance:` 中声明的外观通道 |
| `captureBakedStructure` / `compareBakedSite` | 烘焙树指纹与结构漂移失败（角色/插槽，绝不比 prose） |
| `verifyBakedVariants` / `verifyBakedDiagrams` | 对照参考树校验烘焙变体与渲染图表 |
| `verifyDeployedSite` / `reportDeployedSite` | 对照 `deployment:` 策略与基线审计部署产物 |

常用属性：`-PsiteStructureRoot=<dir>`（默认 `.`）、`-PsiteStructureModel=<file>`、
`-PsiteStructureForbiddenTerms=<csv>`、`-PbakedStructureGolden=<file>`、
`-PdeployedSiteReportDir=<dir>`、`-PdeployedSiteWriteBaseline=true`。

## 日常命令

```bash
./gradlew generateSite -Pstructure=pos            # 确定性脚手架
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # JBake 参考树
./gradlew bakeVariants                            # 每个可部署 i18n 变体
./gradlew pagefind                                # 全文搜索索引
./gradlew serve                                   # 本地静态服务器（端口 8820, -PservePort）
./gradlew publishSite                             # bake（+ 变体、pagefind）+ 部署 gh-pages
./gradlew publishSiteAll                          # 所有已配置目标（Pages + Netlify）
```

完整任务目录（i18n 翻译、变体维护与重开、审计、图片、Netlify、DNS）及全部 `-P` 属性
见[插件指南](../bakery-plugin/README.md)。

## 前置条件

- **Java** 25（toolchain）
- **Gradle** 9.9.4+（每个消费者自带 wrapper）
- **Node.js** 26（Pagefind、Playwright，经 Gradle Node 插件 `7.1.0`）
- **Ollama** 用于翻译与写作任务 —— 轮换 `11437–11465`；`11435–11436` 禁用；
  `11434` 保留（仅明确 dogfooding）。允许的模型：`gpt-oss:120b-cloud`、
  `gemma4:31b-cloud`、`deepseek-v4.1-flash:cloud`。CI 使用专用端口 `11466–11467`
  和 `qwen3:0.6b`。

## 故障排查

| 症状 | 修复 |
|------|------|
| `configPath is not set` | 设置 `bakery { configPath = "site.yml" }`、`gradle.properties` 的 `bakery.config.path` 或 `-Pbakery.config.path=...` |
| `Failed to parse configuration file` | 修正 YAML；插件回退到 scaffold-only |
| `Unknown site structure '<mode>'` | 使用 `basic`、`blog`、`personal-brand`、`pos` 或 `software-lib` |
| `i18n.mode=baked requires a variants tree` | 创建 `{bake}/i18n/{lang}/` 或使用 `mode: auto` |
| `missing toc-title label` | 通过 `-PvariantTocTitleLabels=<file.properties>` 提供站点数据文件 |
| 缺少 Netlify 令牌 | 导出 `netlify.tokenEnv` 指定的环境变量 |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| 缺少 Playwright Chromium | `./gradlew installPlaywright` |
| gh-pages push 被拒 | 检查 JGit 凭证与 `site.yml` 的 `pushPage` |

治理见 [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc)，任务运行器指南与插件内部
见 [`bakery-plugin/README.md`](../bakery-plugin/README.md)。

## 许可证

Apache License 2.0 —— 见 [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE)。

---

_CCCP Education 生态系统的一部分 —— `groupId: education.cccp`._
