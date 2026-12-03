package io.github.ra1nyy13.cocktailmaster.data.remote.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val BACKEND_URL = "https://cocktailmaster-ina0.onrender.com/api/v1/"
internal const val COCKTAIL_DB_URL = "https://www.thecocktaildb.com/api/json/v1/1/"

internal class NetworkConfig(
    backend: String = BACKEND_URL,
    allowLocalHttp: Boolean = false,
) {
    val backendUrl: HttpUrl = parse(backend, allowLocalHttp)
    val cocktailDbUrl: HttpUrl = parse(COCKTAIL_DB_URL, false)

    private fun parse(
        value: String,
        allowLocalHttp: Boolean,
    ): HttpUrl {
        val url = requireNotNull(value.toHttpUrlOrNull()) { "Некорректный базовый URL" }
        require(
            value.endsWith("/") && url.query == null && url.fragment == null &&
                url.username.isEmpty() && url.password.isEmpty(),
        ) { "Базовый URL должен завершаться / и не содержать параметры или credentials" }
        require(url.isHttps || (allowLocalHttp && url.host in localHosts)) { "Разрешён HTTPS или локальный HTTP в debug" }
        return url
    }

    private companion object {
        val localHosts = setOf("10.0.2.2", "127.0.0.1", "localhost")
    }
}
