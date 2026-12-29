package bakery.injection

public val configInjectors: Map<String, ConfigInjector> =
    InjectorRegistry.all
        .mapValues { (_, spec) -> ConfigInjector { lines, resolver -> spec.inject(lines, resolver) } }
