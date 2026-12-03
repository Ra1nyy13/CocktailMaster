package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkErrorMapper
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkOperation
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals

internal class NetworkErrorMapperTest {
    private val mapper = NetworkErrorMapper()

    @ParameterizedTest
    @CsvSource(
        "401,unexpected",
        "403,unexpected",
        "404,invalidResponse",
        "408,timeout",
        "500,unavailable",
        "502,unavailable",
        "503,unavailable",
        "504,timeout",
    )
    fun mapsStandardHttpFailures(
        status: Int,
        expected: String,
    ) {
        val error =
            when (expected) {
                "invalidResponse" -> DomainError.InvalidResponse
                "timeout" -> DomainError.Timeout
                "unavailable" -> DomainError.ServiceUnavailable
                else -> DomainError.Unexpected
            }
        assertEquals(error, mapper.http(status, "<html>".toResponseBody(), operation = NetworkOperation.IngredientLookup))
    }

    @ParameterizedTest
    @CsvSource("1,1", "60,60", "0,", "-4,", "999999999999999999999,", "tomorrow,")
    fun acceptsOnlyPositiveSeconds(
        value: String,
        expected: Long?,
    ) {
        assertEquals(DomainError.RateLimited(expected), mapper.http(429, null, value))
    }

    @Test
    fun separatesRateLimitFromServiceRetry() {
        assertEquals(DomainError.ServiceUnavailableWithRetry(5), mapper.http(503, null, "5"))
        assertEquals(DomainError.ServiceUnavailable, mapper.http(503, null, "0"))
    }

    @Test
    fun mapsBackendSpecificErrors() {
        fun body(code: String) = """{"error":{"code":"$code","message":"Internal text","details":[]}}""".toResponseBody()
        val generation = NetworkOperation.Generation(emptyList())
        assertEquals(
            DomainError.Validation(listOf(InputValidationError.InvalidServerRequest)),
            mapper.http(400, body("INVALID_REQUEST"), operation = NetworkOperation.IngredientList),
        )
        assertEquals(DomainError.Unexpected, mapper.http(400, body("OTHER"), operation = NetworkOperation.IngredientList))
        assertEquals(DomainError.InvalidResponse, mapper.http(502, body("INVALID_GENERATION_RESULT"), operation = generation))
        assertEquals(DomainError.ServiceUnavailable, mapper.http(502, body("INVALID_GENERATION_RESULT")))
    }

    @Test
    fun mapsIoFailuresByCause() {
        for (error in listOf(
            UnknownHostException(),
            ConnectException(),
        )) {
            assertEquals(DomainError.NetworkUnavailable, mapper.transport(error))
        }
        for (error in listOf(
            SocketTimeoutException(),
            InterruptedIOException("timeout"),
        )) {
            assertEquals(DomainError.Timeout, mapper.transport(error))
        }
        for (error in listOf(
            IOException(),
            SSLHandshakeException("bad certificate"),
        )) {
            assertEquals(DomainError.Unexpected, mapper.transport(error))
        }
    }
}
