package bakery

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import bakery.RepositoryConfiguration.Companion.CNAME
import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
import com.fasterxml.jackson.databind.module.SimpleModule
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.module.kotlin.readValue
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import contracts.i18n.OllamaConfig
import org.gradle.api.Project
import org.slf4j.Logger
import java.io.File
import java.io.IOException
import java.net.JarURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.jar.JarFile
import kotlin.text.Charsets.UTF_8

public typealias FsError = String
public typealias FsResult = Either<FsError, Unit>

// BKY-CONFIG-ROUNDTRIP — `contracts.i18n.OllamaConfig` exposes *derived* getters
// (`portRange`, `isConfigured`) that Jackson serialises like stored fields.
// `collectSiteConfig` therefore wrote a `site.yml` carrying `portRange`, which
// the same parser then rejected (`Unrecognized field "portRange"`), leaving the
// site without a deployable configuration. The mixin keeps the persisted YAML
// to the contract's stored fields so `saveConfiguration` → `read` round-trips.
private abstract class OllamaConfigYamlMixin {
    @get:JsonIgnore
    abstract val portRange: IntRange

    @get:JsonIgnore
    abstract val isConfigured: Boolean
}

public object FileSystemManager {
    public val String.isYmlUri: Boolean
        get() =
            runCatching {
                val uri = URI(this)
                uri.path?.endsWith(".yml", ignoreCase = true) ?: false
            }.getOrDefault(false)

    public fun copyResourceDirectory(
        resourcePath: String,
        targetDir: File,
        project: Project,
    ): FsResult {
        val resource = BakeryPlugin::class.java.classLoader.getResource(resourcePath)

        project.logger.info("Attempting to copy resource: $resourcePath")
        project.logger.info("Resource URL: $resource")

        if (resource == null) {
            val errorMsg = "Resource directory not found: $resourcePath"
            project.logger.error(errorMsg)
            return errorMsg.left()
        }

        return copyFromResourceUrl(resourcePath, targetDir, project, resource)
    }

    internal fun copyFromResourceUrl(
        resourcePath: String,
        targetDir: File,
        project: Project,
        resource: java.net.URL,
    ): FsResult =
        when (resource.protocol) {
            "jar" -> copyFromJarUrl(resourcePath, targetDir, project, resource)
            "file" -> copyFromFileSystemUrl(resourcePath, targetDir, project, resource)
            else -> {
                val errorMsg = "Unsupported resource protocol: ${resource.protocol}"
                project.logger.error(errorMsg)
                errorMsg.left()
            }
        }

    internal fun copyFromJarUrl(
        resourcePath: String,
        targetDir: File,
        project: Project,
        jarUrl: java.net.URL,
    ): FsResult =
        try {
            openJar(jarUrl).use { jar ->
                val normalizedPath = resourcePath.removeSuffix("/") + "/"
                val destDir = targetDir.resolve(resourcePath)
                var copiedCount = 0

                jar
                    .entries()
                    .asSequence()
                    .filter { entry ->
                        entry.name.startsWith(normalizedPath) &&
                            !entry.isDirectory &&
                            entry.name != normalizedPath
                    }.forEach { entry ->
                        val relativePath = entry.name.removePrefix(normalizedPath)
                        val targetFile = destDir.resolve(relativePath)

                        @Suppress("LoggingSimilarMessage")
                        project.logger.info("Copying: ${entry.name} -> ${targetFile.absolutePath}")

                        targetFile.parentFile.mkdirs()

                        jar.getInputStream(entry).use { input ->
                            targetFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        copiedCount++
                    }
                project.logger.lifecycle("✓ Copied $copiedCount files from $resourcePath to ${destDir.absolutePath}")
            }
            Unit.right()
        } catch (e: Exception) {
            project.logger.error("Error copying from JAR: ${e.message}", e)
            (e.message ?: "Unknown error copying from JAR").left()
        }

    /**
     * The plugin class loader serves a packaged resource as
     * `jar:file:/…/plugin.jar!/site` — a URL that [File] cannot open
     * (`URI is not hierarchical`). Unit tests hand a plain `file:` URL to a jar,
     * which is why the failure only surfaced in a real consumer build.
     */
    private fun openJar(jarUrl: java.net.URL): JarFile =
        when (jarUrl.protocol) {
            "jar" -> {
                val connection = jarUrl.openConnection() as JarURLConnection
                connection.useCaches = false
                connection.jarFile
            }
            else -> JarFile(File(jarUrl.toURI()))
        }

    internal fun copyFromFileSystemUrl(
        resourcePath: String,
        targetDir: File,
        project: Project,
        resource: java.net.URL,
    ): FsResult =
        try {
            val sourceDir = File(resource.toURI())
            val destDir = targetDir.resolve(resourcePath)

            project.logger.info("Source: ${sourceDir.absolutePath}")
            project.logger.info("Destination: ${destDir.absolutePath}")

            if (!sourceDir.exists()) {
                return "Source directory does not exist: ${sourceDir.absolutePath}".left()
            }
            if (!sourceDir.isDirectory) {
                return "Source is not a directory: ${sourceDir.absolutePath}".left()
            }
            destDir.parentFile.mkdirs()
            val copiedCount =
                sourceDir
                    .walkTopDown()
                    .filter { it.isFile }
                    .count { sourceFile ->
                        val relativePath = sourceFile.relativeTo(sourceDir).path
                        val targetFile = destDir.resolve(relativePath)
                        project.logger.info("Copying: ${sourceFile.absolutePath} -> ${targetFile.absolutePath}")
                        targetFile.parentFile.mkdirs()
                        sourceFile.copyTo(targetFile, overwrite = true)
                        true
                    }
            project.logger.lifecycle("✓ Copied $copiedCount files from $resourcePath to ${destDir.absolutePath}")
            Unit.right()
        } catch (e: Exception) {
            project.logger.error("Error copying from file system: ${e.message}", e)
            (e.message ?: "Unknown error copying from file system").left()
        }

    // Publishing logic
    public fun createRepoDir(
        path: String,
        logger: Logger,
    ): File =
        path.let(::File).apply {
            if (exists() && !isDirectory) {
                if (delete()) {
                    logger.info("$name exists as file and successfully deleted.")
                } else {
                    throw "$name exists and must be a directory".run(::IOException)
                }
            }

            if (exists()) {
                if (deleteRecursively()) {
                    logger.info("$name exists as directory and successfully deleted.")
                } else {
                    throw "$name exists as a directory and cannot be deleted".run(::IOException)
                }
            }

            if (!exists()) {
                logger.info("$name does not exist.")
            } else {
                throw IOException("$name must not exist anymore.")
            }

            if (!exists()) {
                if (mkdirs()) {
                    logger.info("$name as directory successfully created.")
                } else {
                    throw IOException("$name as directory cannot be created.")
                }
            }
        }

    /**
     * Copies the baked tree into the publication repository.
     *
     * BKY-NETLIFY (D4) — the baked tree is **not** deleted any more: a second
     * deployment target must be able to consume the same payload in the same
     * build, and a post-deploy check must be able to inspect what was shipped.
     * Only the temporary repository is cleaned up (see `GitService`).
     */
    public fun copyBakedFilesToRepo(
        bakeDirPath: String,
        repoDir: File,
        logger: Logger,
    ): FsResult =
        try {
            bakeDirPath
                .also { "bakeDirPath : $it".let(logger::info) }
                .let(::File)
                .apply { copyTreePreservingAttributes(this, repoDir) }
            Unit.right()
        } catch (e: Exception) {
            (e.message ?: "An error occurred during file copy.").left()
        }

    /**
     * BKY-CI-MIRROR — `File.copyRecursively` drops the POSIX mode, so the CI
     * mirror payload's `gradlew` was committed non-executable (100644) and the
     * site `./gradlew` failed with `Permission denied`. Copy with the file
     * attributes (mode, timestamps) preserved.
     */
    internal fun copyTreePreservingAttributes(
        source: File,
        target: File,
    ) {
        if (!source.exists()) {
            throw IOException("${source.absolutePath} does not exist")
        }
        source.walkTopDown().forEach { file ->
            val destination = target.resolve(file.relativeTo(source))
            if (file.isDirectory) {
                destination.mkdirs()
            } else {
                destination.parentFile?.mkdirs()
                Files.copy(
                    file.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.COPY_ATTRIBUTES,
                )
            }
        }
    }

    public val yamlMapper: ObjectMapper by lazy {
        YAMLFactory()
            .let(::ObjectMapper)
            .disable(WRITE_DATES_AS_TIMESTAMPS)
            .registerKotlinModule()
            .registerModule(
                SimpleModule().setMixInAnnotation(
                    OllamaConfig::class.java,
                    OllamaConfigYamlMixin::class.java,
                ),
            )
    }

    public fun SiteConfiguration.createCnameFile(project: Project) {
        project.layout.buildDirectory
            .get()
            .asFile
            .resolve(bake.destDirPath)
            .resolve(CNAME)
            .run {
                if (exists()) delete()
                if (bake.cname.isNotBlank()) {
                    apply(File::createNewFile)
                        .writeText(bake.cname, UTF_8)
                }
            }
    }

    public fun Project.from(configPath: String): Either<Exception, SiteConfiguration> = read(file(configPath))

    public fun Project.read(configFile: File): Either<Exception, SiteConfiguration> =
        try {
            yamlMapper.readValue<SiteConfiguration>(configFile).right()
        } catch (e: Exception) {
            logger.warn("Failed to read site configuration from ${configFile.absolutePath}: ${e.message}")
            e.left()
        }
}
