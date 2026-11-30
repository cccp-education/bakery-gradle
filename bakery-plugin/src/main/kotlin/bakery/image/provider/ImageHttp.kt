package bakery.image.provider

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class ImageHttpResponse(
    val status: Int,
    val body: ByteArray,
    val contentType: String,
)

interface ImageHttp {
    fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): ImageHttpResponse

    fun postJson(
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: String,
    ): ImageHttpResponse
}

class JavaImageHttp(
    timeoutSeconds: Long = 60,
) : ImageHttp {
    private val client =
        HttpClient
            .newBuilder()
            .connectTimeout(Duration.ofSeconds(timeoutSeconds))
            .build()
    private val timeout = Duration.ofSeconds(timeoutSeconds)

    override fun get(
        url: String,
        headers: Map<String, String>,
    ): ImageHttpResponse =
        send(
            HttpRequest
                .newBuilder(URI.create(url))
                .timeout(timeout)
                .GET(),
            headers,
        )

    override fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String,
    ): ImageHttpResponse =
        send(
            HttpRequest
                .newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, Charsets.UTF_8)),
            headers,
        )

    private fun send(
        builder: HttpRequest.Builder,
        headers: Map<String, String>,
    ): ImageHttpResponse {
        headers.forEach { (key, value) -> builder.header(key, value) }
        val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
        return ImageHttpResponse(
            status = response.statusCode(),
            body = response.body(),
            contentType = response.headers().firstValue("content-type").orElse(""),
        )
    }
}
