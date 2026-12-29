package bakery.injection

public fun interface ConfigInjector {
    public fun inject(
        lines: MutableList<String>,
        resolver: (String, String) -> String,
    )
}
