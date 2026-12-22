package com.jandrishti.app.core.network

import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.UrlResolver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val CONNECT_TIMEOUT_S = 20L
    private const val READ_TIMEOUT_S = 30L
    private const val WRITE_TIMEOUT_S = 30L

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    private fun baseOkHttp(): OkHttpClient.Builder = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_S, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .apply {
            if (BuildConfig.DEBUG) {
                // BASIC logs method, URL and status only — never headers, tokens or bodies.
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }

    @Provides
    @Singleton
    @PlainApi
    fun providePlainApi(json: Json): JanDrishtiApi = buildApi(baseOkHttp().build(), json)

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
    ): OkHttpClient = baseOkHttp()
        .addInterceptor(authInterceptor)
        .authenticator(tokenAuthenticator)
        .build()

    @Provides
    @Singleton
    fun provideApi(client: OkHttpClient, json: Json): JanDrishtiApi = buildApi(client, json)

    private fun buildApi(client: OkHttpClient, json: Json): JanDrishtiApi {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(UrlResolver.apiBaseUrl(BuildConfig.API_BASE_URL))
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(JanDrishtiApi::class.java)
    }
}
