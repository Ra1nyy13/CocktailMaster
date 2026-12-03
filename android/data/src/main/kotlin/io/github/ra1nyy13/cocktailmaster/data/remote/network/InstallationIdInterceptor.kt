package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.data.installation.InstallationIdProvider
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

internal class InstallationIdInterceptor(
    private val endpoint: HttpUrl,
    private val provider: InstallationIdProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "POST" || request.url != endpoint) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("X-Installation-ID", provider.getInstallationId()).build())
    }
}
