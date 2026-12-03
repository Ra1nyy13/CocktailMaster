package io.github.ra1nyy13.cocktailmaster.data.fixture

import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.retrofit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.io.Closeable
import java.util.concurrent.TimeUnit

internal class LocalHttp : Closeable {
    val server = MockWebServer()
    val baseUrl = server.url("/api/v1/")
    private val clients = mutableListOf<OkHttpClient>()

    fun <T> api(
        type: Class<T>,
        client: OkHttpClient = HttpClientFactory().create(HttpClientRole.CATALOG),
    ): T {
        clients += client
        return retrofit(baseUrl, client).create(type)
    }

    fun enqueue(
        body: String,
        status: Int = 200,
    ) {
        server.enqueue(MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body))
    }

    fun request(): RecordedRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

    override fun close() {
        clients.forEach { it.dispatcher.cancelAll() }
        server.close()
        clients.forEach {
            it.connectionPool.evictAll()
            it.dispatcher.executorService.shutdown()
        }
    }
}

internal fun id(n: Int): String = "abcdef00-0000-0000-0000-" + n.toString().padStart(12, '0')

internal fun ingredient(
    n: Int = 1,
    name: String = "Джин",
    uuid: String = id(n),
): String = """{"id":"$uuid","name":"$name","category":{"code":"BASE","displayName":"Основа"},"allowedActions":["ADD"],"assetKey":null}"""

internal fun page(
    offset: Long = 0,
    total: Long,
    vararg items: String,
    limit: Int = 100,
): String = """{"offset":$offset,"limit":$limit,"total":$total,"items":[${items.joinToString()}]}"""
