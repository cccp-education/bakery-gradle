package bakery.image

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import java.io.File

public data class ImageManifest(
    val version: Int = 1,
    val entries: Map<String, GeneratedImageAsset> = emptyMap(),
)

public object ImageManifestStore {
    private val mapper = jacksonObjectMapper()

    public fun read(file: File): ImageManifest {
        if (!file.isFile) return ImageManifest()
        return runCatching { mapper.readValue<ImageManifest>(file) }.getOrDefault(ImageManifest())
    }

    public fun write(
        file: File,
        manifest: ImageManifest,
    ) {
        file.parentFile?.mkdirs()
        mapper.writerWithDefaultPrettyPrinter().writeValue(file, manifest)
    }
}
