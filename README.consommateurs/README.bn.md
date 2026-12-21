<!-- translated from README.md rev 0.0.85 -->
# bakery-gradle — কনজিউমার উদাহরণ

> `bakery-gradle` প্লাগইনের ক্লোনযোগ্য কনজিউমার উদাহরণ — **JBake 2.7.0 + Thymeleaf**-ভিত্তিক স্ট্যাটিক সাইট জেনারেটরের জন্য বিল্ড-স্ক্রিপ্ট সেটআপ ও `site.yml` কনফিগারেশন, যাতে data-free সাইট কাঠামো, 22 ভাষার i18n, নির্ধারক ভ্যারিয়েন্ট রক্ষণাবেক্ষণ, LLM-সহায়ক লেখা ও মাল্টি-টার্গেট ডেলিভারি রয়েছে।

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/bakery-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/bakery-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.bakery.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.bakery)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/bakery-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/bakery-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/bakery-gradle?label=License)](../bakery-plugin/LICENCE)

- **প্লাগইন সংস্করণ**: `0.0.85` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.bakery`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **প্রকাশনা**: Maven Central **এবং** Gradle Plugin Portal — একই commit, tag `vX.Y.Z`

🌐 ভাষা: [English](../README.md) | [中文](README.zh.md) | [हिन्दी](README.hi.md) | [Español](README.es.md) | [Français](README.fr.md) | [العربية](README.ar.md) | **বাংলা** | [Português](README.pt.md) | [Русский](README.ru.md) | [اردو](README.ur.md)

---

## এই রিপোজিটরি কী

এই রিপোজিটরি একটি **সরাসরি ক্লোনযোগ্য কনজিউমার উদাহরণ**: রুট বিল্ড প্রকাশিত প্লাগইনকে
ঠিক তেমনভাবে প্রয়োগ করে যেভাবে একটি বাহ্যিক প্রজেক্ট করে, এবং প্রত্যাশিত `site.yml`
কনফিগারেশন দেখায়। প্লাগইনটি [`bakery-plugin/`](../bakery-plugin/README.md)-এ তার নিজস্ব
**স্বতন্ত্র বিল্ডে** থাকে (নিজস্ব wrapper, settings, ভার্সন ক্যাটালগ, সোর্স, টেস্ট ও CI)।
রুট কখনো প্লাগইন বিল্ড করে না: এটি প্রকাশিত সংস্করণ ব্যবহার করে।

```
.
├── build.gradle.kts              # কনজিউমার বিল্ড — education.cccp.bakery প্রয়োগ করে
├── settings.gradle.kts           # rootProject.name = "bakery-gradle"
├── gradle/libs.versions.toml     # ন্যূনতম কনজিউমার ক্যাটালগ (প্লাগইন সংস্করণ)
├── site.yml                      # ইনস্ট্যান্স মান ও গোপনীয়তা (gitignored — কখনো commit নয়)
├── site/                         # JBake কনটেন্ট, টেমপ্লেট ও অ্যাসেট (ডেমো সাইট)
├── maquette/                     # UI মকআপ ও ক্লায়েন্ট অ্যাসেট
└── bakery-plugin/                # প্লাগইনের স্বতন্ত্র বিল্ড (টাস্ক রানার গাইডের জন্য এর README দেখুন)
```

`site.yml` **gitignored** এবং ইনস্ট্যান্স মান (host, brand, repository, tokens, providers)
রাখে। ভার্সনকৃত কাঠামো `site.model.yml`-এ থাকে (নিচে দেখুন)।

## দ্রুত শুরু

```bash
git clone <repository-url>
cd bakery-gradle

./gradlew tasks                       # কনজিউমার বিল্ড প্রকাশিত প্লাগইন resolve করে
./gradlew bake                        # JBake দিয়ে ডেমো সাইট render করুন
./gradlew serve                       # বেক করা সাইট স্থানীয়ভাবে serve করুন (পোর্ট 8820)
```

প্রকাশিত সংস্করণের বদলে প্লাগইনের স্থানীয় বিল্ড পরীক্ষা করতে:

```bash
cd bakery-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## বিল্ড স্ক্রিপ্টে প্লাগইন ব্যবহার

`settings.gradle.kts` স্ট্যান্ডার্ড রিপোজিটরি থেকে প্লাগইন resolve করে (`mavenLocal()`
স্থানীয় প্রকাশিত বিল্ডকে অগ্রাধিকার দেয়):

```kotlin
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        mavenLocal()
    }
}
```

`build.gradle.kts` প্লাগইন প্রয়োগ করে এবং YAML কনফিগারেশনের দিকে ইঙ্গিত করে:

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

`configPath` `gradle.properties` (`bakery.config.path=site.yml`) বা কমান্ড লাইন
(`-Pbakery.config.path=site.yml`) থেকেও আসতে পারে। `configPath` অনুপস্থিত, নেই বা
অবৈধ হলে প্লাগইন **scaffold-only মোডে** যায়: `generateSite`, `generateSiteFromIntention`
ও `deployProfile` পাওয়া যায়। `site.yml`-এর অন্যান্য সব পথ (`bake.srcPath`,
`pushPage.from`, `pushMaquette.from`, `pushProfile.from`) কনফিগ ফাইলের ডিরেক্টরির
সাপেক্ষে resolve হয়।

## YAML কনফিগারেশন — `site.yml`

শীর্ষ-স্তরের সেকশনগুলো ঐচ্ছিক: সাইট শুধু যা ঘোষণা করে তা সক্রিয় করে। গোপনীয়তা এখানে
থাকে (ফাইল gitignored) এবং লগ ও রিপোর্টে mask হয়।

### Bake ও ডিপ্লয়মেন্ট

```yaml
bake:
  srcPath: "site"          # JBake সোর্স রুট (content, templates, assets)
  destDirPath: "bake"      # বেক করা আউটপুট, build ডিরেক্টরির সাপেক্ষে
  cname: ""                # Pages payload-এ লেখা CNAME

pushPage:                  # GitHub Pages ডিপ্লয়মেন্ট (git push, JGit)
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

pushMaquette:              # ঐচ্ছিক: UI মকআপ push
  from: "maquette"
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "maquette"

pushProfile:               # ঐচ্ছিক: প্রোফাইল ফাইল push (README.adoc, …)
  from: "."
  to: "cvs"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "profile"
profileFiles: ["README.adoc"]

pushCiMirror:              # ঐচ্ছিক: সাইট সোর্স + CI মিরর অন্য repo-তে প্রকাশ
  from: "."
  to: "ci-mirror-push"
  repo: { name: "", repository: "", credentials: { username: "", password: "" } }
  branch: "main"
  message: "ci mirror"
```

### ভাষা ও i18n

```yaml
language: "fr"             # সক্রিয় রেফারেন্স ভাষা
supportedLanguages: [fr, en, ar]   # ঐচ্ছিক নিষেধাজ্ঞা (N0 ক্যাটালগ: 22 ভাষা)

i18n:
  mode: auto               # auto | baked | client | none
  sourceLanguage: "fr"
  languages: [fr, en, ar]  # খালি = N0 ক্যাটালগ
  dictionaries: []         # client মোড: i18n*.js পথ (প্রথা অনুযায়ী স্বয়ংক্রিয় সনাক্ত)
```

- `baked` — প্রতিটি ভাষার জন্য `{bake}/i18n/{lang}/`-এর নিচে একটি ভ্যারিয়েন্ট ট্রি,
  নিজস্ব head, Pagefind bundle ও ভাষা সুইচারসহ বেক করা।
- `client` — একটি ট্রি ও রানটাইমে বদলানো JS অভিধান, key কভারেজ ও প্রকাশনা সমতার সাথে।
- `none` — একভাষী সাইট।
- `auto` (ডিফল্ট) — লেআউট সিদ্ধান্ত নেয় (ভ্যারিয়েন্ট → `baked`, অভিধান → `client`,
  কোনোটিই নয় → `none`)। ট্রির বিরোধী স্পষ্ট মোড কনফিগারেশন ত্রুটি (`verifyConfigurationMapping`)।

### SEO, Netlify, DNS

```yaml
seo:                       # opt-in: canonical, hreflang, OG, Twitter, JSON-LD inject করে
  siteName: "<site name>"
  brand: "<brand>"
  defaultOgImage: "/img/og-default.png"
  twitterHandle: "@handle"
  websiteUrl: "https://example.org/"
  inLanguage: "fr"
  person:
    name: "<author>"
    url: "https://example.org/about/"
    jobTitle: "<title>"
    sameAs: ["https://github.com/<user>"]

netlify:                   # opt-in অতিরিক্ত টার্গেট (direct upload API)
  siteId: "<site-id>"      # কখনো গোপনীয়তা নয়
  tokenEnv: NETLIFY_AUTH_TOKEN   # environment variable-এর নাম, তার মান নয়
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

dns:                       # opt-in OVH provisioning (ডিফল্ট dry-run)
  provider: "ovh"
  domain: "example.org"
  dryRun: true
  records:
    - { type: "A", name: "@", value: "185.199.108.153", ttl: 3600 }
    - { type: "CNAME", name: "www", value: "<org>.github.io.", ttl: 3600 }
  credentials: { applicationKey: "", applicationSecret: "", consumerKey: "" }
```

### নিবন্ধের ছবি, ফর্ম নিরাপত্তা, সাইট chrome

```yaml
images:                    # opt-in AI নিবন্ধ কার্ড / og:image (provider চেইন)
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
  # provider creds environment variable-এর নাম
  # (cloudflareAccountIdEnv, cloudflareTokenEnv, huggingFaceTokenEnv,
  # geminiApiKeyEnv, qwenApiKeyEnv) — কখনো inline মান নয়

contact:                   # opt-in যোগাযোগ ফর্ম সুদৃঢ়ীকরণ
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

পুরোনো সেকশন `firebase`, `googleForms`, `firebaseAuth`, `comments`, `analytics`,
`newsletter` ও `ollama` একই আকারে সমর্থিত থাকে (দেখুন `SiteConfiguration.kt`)।
`ollama` অনুবাদ কাজে ব্যবহৃত LLM endpoint/model রাখে; `bakery { ia { … } }` DSL
পছন্দের প্রবেশপথ।

## Data-free সাইট কাঠামো — `site.model.yml`

সাইট তার gitignored `site.yml`-এর পাশে একটি **কাঠামো চুক্তি (structure contract)**
ভার্সনকৃত করতে পারে। মডেলে কোনো prose বা গোপনীয়তা নেই: identity মান `{{placeholders}}`
যা চালানোর সময় `site.yml` থেকে resolve হয়। Parsing কঠোর — অজানা key স্পষ্টভাবে ব্যর্থ হয়।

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

ঐচ্ছিক ব্লক:

- `subsite: { id, mount, parent }` — কোনো পথের নিচে মাউন্ট করা সাব-সাইট (যেমন
  `/magic-stick/`-এর নিচে ডকুমেন্টেশন সাইট) বিদ্যমান মোডের **instance**, নতুন মোড নয়।
- `appearance:` — appearance passes ঘোষণা করে (contact legend, Pagefind scope,
  search wiring, hreflang, ভাষা সুইচার, header chrome, chrome surfaces,
  sitemap/robots SEO)। labels, slots, anchors ও markers সাইট ডেটা।
- `deployment:` — deployment অডিট নীতি এবং `verifyDeployedSite`-এর ব্যবহৃত
  artifact/diagram/language-coverage baseline।
- `pos:` — শুধু `mode: pos`-এর জন্য; point-of-sale ডেটা (মূল্য, প্রশিক্ষণ, workflows,
  brand book, Firebase/Firestore চুক্তি) রাখে, fail-fast যাচাইকৃত।

কাঠামো কাজ (কোনো `site.yml` লাগে না):

| কাজ | উদ্দেশ্য |
|-----|---------|
| `generateSite -Pstructure=<mode>` | মোড থেকে নির্ধারক scaffold (`basic`, `blog`, `personal-brand`, `pos`, `software-lib`) |
| `captureSiteStructure` | সাইট থেকে `site.model.yml` বের করে (পথ + `jbake.properties`, কখনো content body বা `site.yml` নয়) |
| `verifySiteStructure` | চুক্তি guard: ডিরেক্টরি, টেমপ্লেট, কনটেন্ট, i18n লেআউট, সাব-সাইট মাউন্ট, privacy |
| `applySiteAppearance` | `appearance:`-এ ঘোষিত appearance passes চালায় |
| `captureBakedStructure` / `compareBakedSite` | বেক করা ট্রির fingerprint ও কাঠামোগত drift-এ ব্যর্থতা (roles/slots, কখনো prose নয়) |
| `verifyBakedVariants` / `verifyBakedDiagrams` | রেফারেন্স ট্রির বিরুদ্ধে বেক করা ভ্যারিয়েন্ট ও render করা diagrams যাচাই |
| `verifyDeployedSite` / `reportDeployedSite` | `deployment:` নীতি ও baseline-এর বিরুদ্ধে ডিপ্লয় করা artifact অডিট |

উপযোগী properties: `-PsiteStructureRoot=<dir>` (ডিফল্ট `.`),
`-PsiteStructureModel=<file>`, `-PsiteStructureForbiddenTerms=<csv>`,
`-PbakedStructureGolden=<file>`, `-PdeployedSiteReportDir=<dir>`,
`-PdeployedSiteWriteBaseline=true`।

## দৈনন্দিন কমান্ড

```bash
./gradlew generateSite -Pstructure=pos            # নির্ধারক scaffold
./gradlew verifySiteStructure -PsiteStructureRoot=.
./gradlew bake                                    # JBake রেফারেন্স ট্রি
./gradlew bakeVariants                            # প্রতিটি ডিপ্লয়যোগ্য i18n ভ্যারিয়েন্ট
./gradlew pagefind                                # full-text সার্চ ইনডেক্স
./gradlew serve                                   # স্থানীয় স্ট্যাটিক সার্ভার (পোর্ট 8820, -PservePort)
./gradlew publishSite                             # bake (+ ভ্যারিয়েন্ট, pagefind) + deploy gh-pages
./gradlew publishSiteAll                          # সব কনফিগার করা টার্গেট (Pages + Netlify)
```

সম্পূর্ণ টাস্ক ক্যাটালগ (i18n অনুবাদ, ভ্যারিয়েন্ট রক্ষণাবেক্ষণ ও পুনরায় খোলা, audits,
ছবি, Netlify, DNS) এবং সব `-P` property [প্লাগইন গাইডে](../bakery-plugin/README.md)
নথিভুক্ত।

## পূর্বশর্ত

- **Java** 25 (toolchain)
- **Gradle** 9.9.4+ (প্রতিটি কনজিউমারে wrapper দেওয়া আছে)
- **Node.js** 26 (Pagefind, Playwright, Gradle Node plugin `7.1.0`-এর মাধ্যমে)
- **Ollama** অনুবাদ ও লেখার কাজের জন্য — রোটেশন `11437–11465`; `11435–11436`
  নিষিদ্ধ; `11434` সংরক্ষিত (শুধু স্পষ্ট dogfooding)। অনুমোদিত মডেল:
  `gpt-oss:120b-cloud`, `gemma4:31b-cloud`, `deepseek-v4.1-flash:cloud`। CI ডেডিকেটেড
  পোর্ট `11466–11467` ও `qwen3:0.6b` ব্যবহার করে।

## সমস্যা সমাধান

| উপসর্গ | সমাধান |
|--------|--------|
| `configPath is not set` | `bakery { configPath = "site.yml" }`, `gradle.properties`-এ `bakery.config.path`, বা `-Pbakery.config.path=...` সেট করুন |
| `Failed to parse configuration file` | YAML ঠিক করুন; প্লাগইন scaffold-only-তে ফেরে |
| `Unknown site structure '<mode>'` | `basic`, `blog`, `personal-brand`, `pos` বা `software-lib` ব্যবহার করুন |
| `i18n.mode=baked requires a variants tree` | `{bake}/i18n/{lang}/` তৈরি করুন বা `mode: auto` ব্যবহার করুন |
| `missing toc-title label` | `-PvariantTocTitleLabels=<file.properties>` দিয়ে সাইট ডেটা ফাইল দিন |
| Netlify token নেই | `netlify.tokenEnv`-এ নামকৃত environment variable export করুন |
| `Java heap space` | `export GRADLE_OPTS="-Xmx2g"` |
| Playwright Chromium নেই | `./gradlew installPlaywright` |
| gh-pages push প্রত্যাখ্যাত | JGit creds ও `site.yml`-এর `pushPage` যাচাই করুন |

গভর্নেন্সের জন্য [`bakery-plugin/AGENT.adoc`](../bakery-plugin/AGENT.adoc) এবং
টাস্ক রানার গাইড ও plugin internals-এর জন্য
[`bakery-plugin/README.md`](../bakery-plugin/README.md) দেখুন।

## লাইসেন্স

Apache License 2.0 — দেখুন [`bakery-plugin/LICENCE`](../bakery-plugin/LICENCE)।

---

_CCCP Education ইকোসিস্টেমের অংশ — `groupId: education.cccp`._
