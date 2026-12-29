package bakery.i18n.variant

import org.gradle.api.GradleException
import java.io.File
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.net.URLClassLoader

/**
 * BKY-VARIANT-BAKE-DIAGRAMS US-1 — bake a variant with the very same JBake engine
 * (and `asciidoctor-diagram` extension) as the reference.
 *
 * The JBake Gradle plugin injects `asciidoctor.option.requires` as a **String**
 * on the reference bake. The JBake 2.7.0 launcher, on the other hand, reads it
 * from `jbake.properties` through `getAsciidoctorOption`, which always returns a
 * `List`; `Options.setOption("requires", list)` makes AsciidoctorJ try to load
 * `[asciidoctor-diagram]` and every diagram degrades to a raw `@startuml`
 * listing. This class wraps the loaded `JBakeConfiguration` so `requires` is
 * exposed as a String, exactly like the reference.
 *
 * The engine runs in an isolated class loader built from the `jbakeRuntime`
 * configuration: the plugin classpath resolves AsciidoctorJ 3.x (document
 * plugin) while JBake 2.7.0 is compiled against 2.5.x. Isolation keeps both
 * worlds apart and is the reason the reference `bake` works.
 */
public class FaithfulJbakeBake(
    private val classpath: Collection<File>,
) : AutoCloseable {
    private var loader: URLClassLoader? = null

    public fun bake(
        sourceRoot: File,
        outputDir: File,
    ) {
        // One isolated engine for the whole variant batch: a class loader per
        // variant would reload JRuby 21 times and exhaust the daemon metaspace.
        val engine = loader ?: newLoader().also { loader = it }
        val previous = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = engine
        try {
            bakeWith(engine, sourceRoot, outputDir)
        } finally {
            Thread.currentThread().contextClassLoader = previous
        }
    }

    private fun newLoader(): URLClassLoader {
        val urls = classpath.map { it.toURI().toURL() }.toTypedArray()
        return URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
    }

    override fun close() {
        loader?.close()
        loader = null
    }

    private fun bakeWith(
        loader: ClassLoader,
        sourceRoot: File,
        outputDir: File,
    ) {
        outputDir.mkdirs()

        val configUtilClass = loader.loadClass(CONFIG_UTIL)
        val defaultConfigClass = loader.loadClass(DEFAULT_CONFIG)
        val configInterface = loader.loadClass(CONFIG_INTERFACE)
        val ovenClass = loader.loadClass(OVEN)

        val configUtil = configUtilClass.getDeclaredConstructor().newInstance()
        val base =
            configUtilClass
                .getMethod("loadConfig", File::class.java)
                .invoke(configUtil, sourceRoot)
                ?: throw GradleException("JBake configuration introuvable pour ${sourceRoot.absolutePath}")
        require(defaultConfigClass.isInstance(base)) {
            "JBake a renvoyé ${base.javaClass.name}, attendu $DEFAULT_CONFIG"
        }
        defaultConfigClass
            .getMethod("setDestinationFolder", File::class.java)
            .invoke(base, outputDir)
        defaultConfigClass
            .getMethod("setClearCache", java.lang.Boolean.TYPE)
            .invoke(base, false)

        val handler =
            InvocationHandler { _, method, args ->
                when (method.name) {
                    "getAsciidoctorOptionKeys" -> {
                        val keys = method.invoke(base) as List<*>
                        (keys.map { it.toString() } + REQUIRES_KEY).distinct()
                    }

                    "getAsciidoctorOption" -> {
                        val key = args?.firstOrNull()?.toString()
                        if (key == REQUIRES_KEY) DIAGRAM_EXTENSION else invoke(base, method, args)
                    }

                    else -> invoke(base, method, args)
                }
            }
        val configuration = Proxy.newProxyInstance(loader, arrayOf(configInterface), handler)
        val oven = ovenClass.getConstructor(configInterface).newInstance(configuration)
        ovenClass.getMethod("bake").invoke(oven)

        val errors = ovenClass.getMethod("getErrors").invoke(oven) as? Collection<*>
        if (!errors.isNullOrEmpty()) {
            throw GradleException(
                "JBake a échoué pour ${sourceRoot.absolutePath} : " +
                    errors.joinToString("; ") { it?.toString().orEmpty() },
            )
        }
    }

    private fun invoke(
        target: Any,
        method: java.lang.reflect.Method,
        args: Array<out Any?>?,
    ): Any? =
        try {
            method.invoke(target, *(args ?: emptyArray()))
        } catch (e: InvocationTargetException) {
            throw e.targetException
        }

    private companion object {
        const val CONFIG_UTIL = "org.jbake.app.configuration.ConfigUtil"
        const val DEFAULT_CONFIG = "org.jbake.app.configuration.DefaultJBakeConfiguration"
        const val CONFIG_INTERFACE = "org.jbake.app.configuration.JBakeConfiguration"
        const val OVEN = "org.jbake.app.Oven"
        const val REQUIRES_KEY = "requires"
        const val DIAGRAM_EXTENSION = "asciidoctor-diagram"
    }
}
