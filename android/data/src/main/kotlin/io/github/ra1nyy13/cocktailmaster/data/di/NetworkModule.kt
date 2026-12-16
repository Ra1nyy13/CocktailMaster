package io.github.ra1nyy13.cocktailmaster.data.di

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.data.BuildConfig
import io.github.ra1nyy13.cocktailmaster.data.device.AndroidConnectivitySource
import io.github.ra1nyy13.cocktailmaster.data.device.ConnectivityObserverImpl
import io.github.ra1nyy13.cocktailmaster.data.installation.InstallationIdProvider
import io.github.ra1nyy13.cocktailmaster.data.installation.installationIdProvider
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.GenerationApi
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.IngredientApi
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.BACKEND_URL
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InstallationIdInterceptor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkConfig
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkErrorMapper
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.data.remote.network.retrofit
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    @Provides
    @Singleton
    fun config(): NetworkConfig = NetworkConfig(BuildConfig.BACKEND_OVERRIDE ?: BACKEND_URL, allowLocalHttp = BuildConfig.DEBUG)

    @Provides
    @Singleton
    fun json(): Json = networkJson

    @Provides
    @Singleton
    fun clientFactory(): HttpClientFactory =
        HttpClientFactory(if (BuildConfig.DEBUG) ({ message: String -> Log.d("CocktailHttp", message) }) else null)

    @Provides
    @Singleton
    @BackendCatalog
    fun catalogClient(factory: HttpClientFactory): OkHttpClient = factory.create(HttpClientRole.CATALOG)

    @Provides
    @Singleton
    @BackendGeneration
    fun generationClient(
        factory: HttpClientFactory,
        config: NetworkConfig,
        ids: InstallationIdProvider,
    ): OkHttpClient {
        val endpoint = checkNotNull(config.backendUrl.resolve("generate"))
        return factory.create(HttpClientRole.GENERATION, InstallationIdInterceptor(endpoint, ids))
    }

    @Provides
    @Singleton
    @CocktailDb
    fun cocktailClient(factory: HttpClientFactory): OkHttpClient = factory.create(HttpClientRole.COCKTAIL_DB)

    @Provides
    @Singleton
    @BackendCatalog
    fun catalogRetrofit(
        config: NetworkConfig,
        @BackendCatalog client: OkHttpClient,
        json: Json,
    ): Retrofit = retrofit(config.backendUrl, client, json)

    @Provides
    @Singleton
    @BackendGeneration
    fun generationRetrofit(
        config: NetworkConfig,
        @BackendGeneration client: OkHttpClient,
        json: Json,
    ): Retrofit = retrofit(config.backendUrl, client, json)

    @Provides
    @Singleton
    @CocktailDb
    fun cocktailRetrofit(
        config: NetworkConfig,
        @CocktailDb client: OkHttpClient,
        json: Json,
    ): Retrofit = retrofit(config.cocktailDbUrl, client, json)

    @Provides
    @Singleton
    fun ingredientApi(
        @BackendCatalog retrofit: Retrofit,
    ): IngredientApi = retrofit.create(IngredientApi::class.java)

    @Provides
    @Singleton
    fun generationApi(
        @BackendGeneration retrofit: Retrofit,
    ): GenerationApi = retrofit.create(GenerationApi::class.java)

    @Provides
    @Singleton
    fun cocktailApi(
        @CocktailDb retrofit: Retrofit,
    ): CocktailDbApi = retrofit.create(CocktailDbApi::class.java)

    @Provides
    @Singleton
    fun errorMapper(json: Json): NetworkErrorMapper = NetworkErrorMapper(json)

    @Provides
    @Singleton
    fun executor(
        mapper: NetworkErrorMapper,
        connectivity: ConnectivityObserver,
    ): NetworkExecutor = NetworkExecutor(mapper, connectivity)

    @Provides
    @Singleton
    fun installation(
        @ApplicationContext context: Context,
    ): InstallationIdProvider = installationIdProvider(context)

    @Provides
    @Singleton
    fun connectivity(
        @ApplicationContext context: Context,
    ): ConnectivityObserver = ConnectivityObserverImpl(AndroidConnectivitySource(context.getSystemService(ConnectivityManager::class.java)))
}
