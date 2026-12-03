package io.github.ra1nyy13.cocktailmaster.data.installation

import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InstallationIdInterceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

internal class InstallationIdTest {
    private val id = "abcdef00-0000-0000-0000-000000000001"
    private val other = "abcdef00-0000-0000-0000-000000000002"

    @Test
    fun createsBeforeFirstUseAndReadsAfterReinitialization() {
        var persisted: String? = null
        var writes = 0

        fun store() =
            InstallationIdStore({ persisted }, {
                persisted = it
                writes++
                true
            })
        val first = PersistentInstallationIdProvider(store()) { id }
        assertEquals(id, first.getInstallationId())
        assertEquals(id, persisted)
        assertEquals(id, first.getInstallationId())
        assertEquals(id, PersistentInstallationIdProvider(store()) { other }.getInstallationId())
        assertEquals(1, writes)
    }

    @Test
    fun replacesMalformedStoredValue() {
        var persisted = "1-2-3-4-5"
        val provider =
            PersistentInstallationIdProvider(
                InstallationIdStore({ persisted }, {
                    persisted = it
                    true
                }),
            ) { id }
        assertEquals(id, provider.getInstallationId())
        assertEquals(id, persisted)
    }

    @Test
    fun normalizesStoredUuid() {
        var persisted = id.uppercase()
        val provider =
            PersistentInstallationIdProvider(
                InstallationIdStore({ persisted }, {
                    persisted = it
                    true
                }),
            ) { other }
        assertEquals(id, provider.getInstallationId())
        assertEquals(id, persisted)
    }

    @Test
    fun refusesUnconfirmedValueEvenWhenStorageReturnsIt() {
        var stored: String? = null
        var available = false
        val store =
            InstallationIdStore({ stored }, {
                stored = it
                available
            })
        val provider = PersistentInstallationIdProvider(store) { id }
        assertFailsWith<InstallationIdWriteException> { provider.getInstallationId() }
        assertEquals(id, stored)
        assertFailsWith<InstallationIdWriteException> { provider.getInstallationId() }
        available = true
        assertEquals(id, provider.getInstallationId())
    }

    @Test
    fun concurrentAccessAcrossProvidersWritesOnce() {
        var persisted: String? = null
        var writes = 0
        val store =
            InstallationIdStore({ persisted }, {
                persisted = it
                writes++
                true
            })
        val first = PersistentInstallationIdProvider(store) { id }
        val second = PersistentInstallationIdProvider(store) { other }
        val pool = Executors.newFixedThreadPool(2)
        val ready = CountDownLatch(2)
        try {
            val values =
                listOf(first, second)
                    .map { provider ->
                        pool.submit<String> {
                            ready.countDown()
                            check(ready.await(5, TimeUnit.SECONDS))
                            provider.getInstallationId()
                        }
                    }.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(1, values.toSet().size)
            assertEquals(1, writes)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun sendsSingleHeaderOnlyToMatchingPost() {
        MockWebServer().use { backend ->
            MockWebServer().use { external ->
                val endpoint = backend.url("/api/v1/generate")
                val factory = HttpClientFactory()
                val client = factory.create(HttpClientRole.GENERATION, InstallationIdInterceptor(endpoint) { id })
                val post =
                    Request
                        .Builder()
                        .url(endpoint)
                        .header("X-Installation-ID", other)
                        .post("{}".toRequestBody())
                        .build()
                backend.enqueue(MockResponse())
                client.newCall(post).execute().close()
                assertEquals(listOf(id), backend.takeRequest(5, TimeUnit.SECONDS)?.headers?.values("X-Installation-ID"))
                backend.enqueue(MockResponse())
                client.newCall(Request.Builder().url(endpoint).build()).execute().close()
                assertNull(backend.takeRequest(5, TimeUnit.SECONDS)?.getHeader("X-Installation-ID"))
                external.enqueue(MockResponse())
                client
                    .newCall(
                        Request
                            .Builder()
                            .url(external.url(endpoint.encodedPath))
                            .post("{}".toRequestBody())
                            .build(),
                    ).execute()
                    .close()
                assertNull(external.takeRequest(5, TimeUnit.SECONDS)?.getHeader("X-Installation-ID"))
            }
        }
    }

    @Test
    fun doesNotSendGenerationWhenWriteFails() {
        MockWebServer().use { server ->
            val endpoint = server.url("/api/v1/generate")
            val interceptor = InstallationIdInterceptor(endpoint) { throw InstallationIdWriteException() }
            val client = HttpClientFactory().create(HttpClientRole.GENERATION, interceptor)
            val call =
                client.newCall(
                    Request
                        .Builder()
                        .url(endpoint)
                        .post("{}".toRequestBody())
                        .build(),
                )
            assertFailsWith<InstallationIdWriteException> { call.execute() }
            assertEquals(0, server.requestCount)
        }
    }
}
