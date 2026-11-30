package bakery.image

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import java.io.File

data class ImageManifest(
    val version: Int = 1,
    val entries: Map<String, GeneratedImageAsset> = emptyMap(),
)

object ImageManifestStore {
    private val mapper = jacksonObjectMapper()

    fun read(file: File): ImageManifest {
        if (!file.isFile) return ImageManifest()
        return runCatching { mapper.readValue<ImageManifest>(file) }.getOrDefault(ImageManifest())
    }

    fun write(
        file: File,
        manifest: ImageManifest,
    ) {
        file.parentFile?.mkdirs()
        mapper.writerWithDefaultPrettyPrinter().writeValue(file, manifest)
    }
}
