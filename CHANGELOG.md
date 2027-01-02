# Changelog

All notable changes to `bakery-gradle` are documented in this file.

The format is based on [Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- IMG-10 attribution propagation (pilot): `AttributionCredit`,
  `ArticleImageAttributionReader` (read/validate/render text+escaped HTML of
  image-gradle `<image>.attribution.json` sidecars, no-op when absent) and an
  additive nullable `GeneratedImageAsset.attribution` carried into the image
  manifest (`GenerateArticleImagesTask` reads sidecars on generation and skip).

### Changed

- Re-pinned workspace catalogue to 0.0.281 and conventions workspace plugin to 0.0.62; locks refreshed.
- CNV-20.7 guard deduplication: removed the local `BakeryPluginPublicationTest`
  copy in favour of the convention `verifyPublishedPin` guard configured in
  `publishingConventions`, and removed `BakeryCucumberShardCoverageTest` in
  favour of the convention `verifyShardCoverage` guard (feature partition,
  `@personal` exclusion, build/CI task wiring, functional shard partition, unit
  contract and empty ktlint baseline); `verifyNoGuardDuplication` durably
  enabled.
- Source substitution `includeBuild` is declared inside `pluginManagement` so the
  settings plugin and convention plugins resolve from the source tree instead of
  the published `0.0.61` jar.
- Adoption of the `education.cccp.build.components.plugin` convention facade
  (CNV-27 rollout): `gradle-plugin`, `publishing`, `quality`, `lint`, `kover`
  and `hygiene` are composed through a single plugin id; `smoke` remains an
  explicit opt-in.
- Aligned the workspace catalogue and BOM pins on `0.0.279`, refreshed the
  dependency locks, and durably activated `verifyWorkspaceBomPin` and
  `verifyCentralPortalCentralized` in `gradle.properties`.

### Added

- Adoption of the `education.cccp.build.hygiene` convention (CNV-HYG-3 rollout)
  via conditional `includeBuild` source substitution, `CHANGELOG.md` validation
  and SHA-pinned GitHub Actions across workflows.
- Composite action `.github/actions/checkout-conventions-source`.

### Validation

- Local gates: `compileKotlin compileTestKotlin validatePlugins --offline` and
  `verifyActionsPinned verifyChangelogEntry verifyEvals --offline` green.
- CI proof: manual `test.yml` run documented in the session report.
