package bakery

import contracts.i18n.LanguageCatalog

public object BakeryConstants {
    public const val BAKERY_GROUP: String = "bakery"
    public const val GENERATE_GROUP: String = "generate"
    public const val DEPLOY_GROUP: String = "deploy"
    public const val PUBLISH_GROUP: String = "publish"
    public const val TRANSFORM_GROUP: String = "transform"
    public const val INFO_GROUP: String = "info"
    public const val COLLECT_GROUP: String = "collect"
    public const val VALIDATE_GROUP: String = "validate"
    public const val AUDIT_GROUP: String = "audit"
    public const val BAKE_TASK: String = "bake"
    public const val ASCIIDOCTOR_OPTION_REQUIRES: String = "asciidoctor.option.requires"
    public const val ASCIIDOCTOR_DIAGRAM: String = "asciidoctor-diagram"
    public const val ASCIIDOC_ATTRIBUTES_PROP: String = "asciidoctor.attributes"
    public const val ASCIIDOC_DIAGRAMS_DIRECTORY: String = "imagesDir=diagrams"
    public const val ASCIIDOC_SOURCE_DIR: String = "sourceDir"
    public const val BAKERY_CONFIG_PATH_KEY: String = "bakery.config.path"
    public const val CNAME: String = "CNAME"

    // Single source of truth: the N0 shared contract `contracts.i18n.LanguageCatalog`
    // (i18n-contracts). No local list — kills the split-brain with the catalog.
    public val SUPPORTED_LANGS: Set<String> = LanguageCatalog.supportedCodes()
}
