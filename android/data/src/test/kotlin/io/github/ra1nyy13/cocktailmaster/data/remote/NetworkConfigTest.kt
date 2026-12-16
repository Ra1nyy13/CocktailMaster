package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.BACKEND_URL
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkConfig
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class NetworkConfigTest {
    @Test
    fun validatesBaseAddresses() {
        assertEquals(BACKEND_URL, NetworkConfig().backendUrl.toString())
        assertFailsWith<IllegalArgumentException> { NetworkConfig("https://example.test/api") }
        assertFailsWith<IllegalArgumentException> { NetworkConfig("https://example.test/?x=/") }
        assertFailsWith<IllegalArgumentException> { NetworkConfig("https://user:pass@example.test/") }
        assertFailsWith<IllegalArgumentException> { NetworkConfig("invalid") }
    }

    @Test
    fun allowsPlaintextOnlyForLocalDebug() {
        assertFailsWith<IllegalArgumentException> { NetworkConfig("http://10.0.2.2:8080/api/v1/") }
        assertFailsWith<IllegalArgumentException> { NetworkConfig("http://example.test/", true) }
        assertEquals("10.0.2.2", NetworkConfig("http://10.0.2.2:8080/api/v1/", true).backendUrl.host)
        assertEquals("127.0.0.1", NetworkConfig("http://127.0.0.1:8080/api/v1/", true).backendUrl.host)
    }

    @Test
    fun separatesTimeoutsAndGenerationFollowUps() {
        val factory = HttpClientFactory()
        val read = factory.create(HttpClientRole.CATALOG)
        val external = factory.create(HttpClientRole.COCKTAIL_DB)
        val generation = factory.create(HttpClientRole.GENERATION)
        for (client in listOf(read, external, generation)) {
            assertEquals(10_000, client.connectTimeoutMillis)
            assertEquals(10_000, client.writeTimeoutMillis)
        }
        assertEquals(90_000, read.readTimeoutMillis)
        assertEquals(120_000, read.callTimeoutMillis)
        assertFalse(read.retryOnConnectionFailure)
        assertFalse(read.followRedirects)
        assertEquals(20_000, external.readTimeoutMillis)
        assertEquals(30_000, external.callTimeoutMillis)
        assertTrue(external.retryOnConnectionFailure)
        assertEquals(150_000, generation.readTimeoutMillis)
        assertEquals(180_000, generation.callTimeoutMillis)
        assertFalse(generation.retryOnConnectionFailure)
        assertFalse(generation.followRedirects)
        assertFalse(generation.followSslRedirects)
    }

    @Test
    fun logsOnlyMethodStatusAndBackendRequestId() {
        val logs = mutableListOf<String>()
        val requestId = "abcdef00-0000-0000-0000-000000000001"
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("X-Request-ID", requestId))
            val request =
                Request
                    .Builder()
                    .url(server.url("/api/secret-key/lookup?q=private"))
                    .header("Authorization", "secret")
                    .build()
            HttpClientFactory(logs::add)
                .create(HttpClientRole.CATALOG)
                .newCall(request)
                .execute()
                .close()
            assertEquals(listOf("HTTP GET", "X-Request-ID: $requestId", "HTTP 200"), logs)
        }
    }

    @Test
    fun externalLoggingOmitsRequestIdentifier() {
        val logs = mutableListOf<String>()
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("X-Request-ID", "abcdef00-0000-0000-0000-000000000001"))
            val request = Request.Builder().url(server.url("/secret/")).build()
            HttpClientFactory(logs::add)
                .create(HttpClientRole.COCKTAIL_DB)
                .newCall(request)
                .execute()
                .close()
            assertEquals(listOf("HTTP GET", "HTTP 200"), logs)
        }
    }
}
