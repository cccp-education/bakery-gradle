package bakery.image

import bakery.ConfigResolver

public object ImagesConfigResolver {
    private const val PREFIX = "bakery.images"

    public fun resolve(
        props: Map<String, String>,
        dsl: ImagesDsl,
        yaml: ImagesConfig?,
    ): ImagesConfig {
        val base = yaml ?: ImagesConfig()
        val defaults = ImagesConfig()
        return base.copy(
            enabled =
                ConfigResolver.resolveBoolean(
                    props,
                    PREFIX,
                    "enabled",
                    dsl.enabled,
                    base.enabled,
                    defaults.enabled,
                ),
            provider =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "provider",
                    dsl.provider,
                    base.provider,
                    defaults.provider,
                ),
            providerOrder =
                parseCsv(
                    ConfigResolver.resolveString(
                        props,
                        PREFIX,
                        "providerOrder",
                        dsl.providerOrder,
                        base.providerOrder.joinToString(","),
                        defaults.providerOrder.joinToString(","),
                    ),
                ),
            style =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "style",
                    dsl.style,
                    base.style,
                    defaults.style,
                ),
            scope =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "scope",
                    dsl.scope,
                    base.scope,
                    defaults.scope,
                ),
            maxPerRun =
                ConfigResolver.resolveInt(
                    props,
                    PREFIX,
                    "maxPerRun",
                    dsl.maxPerRun,
                    base.maxPerRun,
                    defaults.maxPerRun,
                ),
            width =
                ConfigResolver.resolveInt(
                    props,
                    PREFIX,
                    "width",
                    dsl.width,
                    base.width,
                    defaults.width,
                ),
            height =
                ConfigResolver.resolveInt(
                    props,
                    PREFIX,
                    "height",
                    dsl.height,
                    base.height,
                    defaults.height,
                ),
            cloudflareBaseUrl =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "cloudflareBaseUrl",
                    "",
                    base.cloudflareBaseUrl,
                    defaults.cloudflareBaseUrl,
                ),
            huggingFaceBaseUrl =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "huggingFaceBaseUrl",
                    "",
                    base.huggingFaceBaseUrl,
                    defaults.huggingFaceBaseUrl,
                ),
            geminiBaseUrl =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "geminiBaseUrl",
                    "",
                    base.geminiBaseUrl,
                    defaults.geminiBaseUrl,
                ),
            qwenBaseUrl =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "qwenBaseUrl",
                    "",
                    base.qwenBaseUrl,
                    defaults.qwenBaseUrl,
                ),
            pollinationsBaseUrl =
                ConfigResolver.resolveString(
                    props,
                    PREFIX,
                    "pollinationsBaseUrl",
                    "",
                    base.pollinationsBaseUrl,
                    defaults.pollinationsBaseUrl,
                ),
            force =
                ConfigResolver.resolveBoolean(
                    props,
                    PREFIX,
                    "force",
                    dsl.force,
                    base.force,
                    defaults.force,
                ),
            dryRun =
                ConfigResolver.resolveBoolean(
                    props,
                    PREFIX,
                    "dryRun",
                    dsl.dryRun,
                    base.dryRun,
                    defaults.dryRun,
                ),
        )
    }

    private fun parseCsv(value: String): List<String> =
        value
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
