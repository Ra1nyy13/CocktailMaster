package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.logging.HttpLoggingInterceptor
import okio.BufferedSink
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

internal val networkJson = Json { ignoreUnknownKeys = true }

internal enum class HttpClientRole { CATALOG, GENERATION, COCKTAIL_DB }

internal fun retrofit(
    url: HttpUrl,
    client: OkHttpClient,
    json: Json = networkJson,
): Retrofit =
    Retrofit
        .Builder()
        .baseUrl(url)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

internal class HttpClientFactory(
    private val log: ((String) -> Unit)? = null,
) {
    fun create(
        role: HttpClientRole,
        installation: Interceptor? = null,
    ): OkHttpClient {
        require(installation == null || role == HttpClientRole.GENERATION)
        val (readSeconds, callSeconds) =
            when (role) {
                HttpClientRole.CATALOG -> 90L to 120L
                HttpClientRole.GENERATION -> 150L to 180L
                HttpClientRole.COCKTAIL_DB -> 20L to 30L
            }
        val generation = role == HttpClientRole.GENERATION
        val cocktailDb = role == HttpClientRole.COCKTAIL_DB
        val builder =
            OkHttpClient
                .Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(readSeconds, TimeUnit.SECONDS)
                .callTimeout(callSeconds, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .retryOnConnectionFailure(cocktailDb)
                .followRedirects(cocktailDb)
                .followSslRedirects(false)
        if (installation != null) builder.addInterceptor(installation)
        if (generation) {
            builder.addInterceptor { chain ->
                val request = chain.request()
                val body = request.body
                chain.proceed(if (body == null) request else request.newBuilder().method(request.method, SingleAttemptBody(body)).build())
            }
        }
        if (role == HttpClientRole.CATALOG) {
            builder.addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                // Для 503 с Retry-After: 0 OkHttp иначе выполняет собственный повтор.
                if (response.code == 503 && response.header("Retry-After")?.trim()?.toLongOrNull() == 0L) {
                    response.newBuilder().removeHeader("Retry-After").build()
                } else {
                    response
                }
            }
        }
        if (log != null) {
            builder.addInterceptor(safeLogging(log))
            if (role != HttpClientRole.COCKTAIL_DB) {
                builder.addInterceptor { chain ->
                    val response = chain.proceed(chain.request())
                    response.header("X-Request-ID")?.let(InternalId::canonical)?.let { log("X-Request-ID: $it") }
                    response
                }
            }
        }
        return builder.build()
    }

    private fun safeLogging(log: (String) -> Unit): HttpLoggingInterceptor =
        HttpLoggingInterceptor { message ->
            when {
                started.containsMatchIn(message) -> log("HTTP " + started.find(message)?.groupValues?.get(1))
                finished.containsMatchIn(message) -> log("HTTP " + finished.find(message)?.groupValues?.get(1))
                message.startsWith("<-- HTTP FAILED") -> log("HTTP failed")
            }
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
            listOf("X-Installation-ID", "Authorization", "Cookie", "Set-Cookie").forEach(::redactHeader)
        }

    private companion object {
        val started = Regex("^--> ([A-Z]+) ")
        val finished = Regex("^<-- ([0-9]{3}) ")
    }
}

// OkHttp 4.12 может создать follow-up на 503 с Retry-After: 0 и некоторые 421.
private class SingleAttemptBody(
    private val delegate: RequestBody,
) : RequestBody() {
    override fun contentType(): MediaType? = delegate.contentType()

    override fun contentLength(): Long = delegate.contentLength()

    override fun isOneShot(): Boolean = true

    override fun writeTo(sink: BufferedSink) = delegate.writeTo(sink)
}
