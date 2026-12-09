package com.kent1ukr.glucochart.core.data.di

import com.kent1ukr.glucochart.core.data.BuildConfig
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.api.LoginApi
import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.interceptor.GlobalHeadersInterceptor
import com.kent1ukr.glucochart.core.data.remote.interceptor.RegionHostInterceptor
import com.kent1ukr.glucochart.core.data.repository.AuthTokenProvider
import com.kent1ukr.glucochart.core.data.remote.interceptor.loggingInterceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

fun provideOkHttpClient(tokenProvider: AuthTokenProvider): OkHttpClient =
    OkHttpClient.Builder()
        .addInterceptor(RegionHostInterceptor(tokenProvider::currentRegion))
        .addInterceptor(GlobalHeadersInterceptor(tokenProvider::currentToken, tokenProvider::currentAccountId))
        .addInterceptor(loggingInterceptor)
        .build()

fun provideRetrofit(client: OkHttpClient): Retrofit =
    Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
        .client(client)
        .build()

fun provideLoginApi(retrofit: Retrofit): LoginApi = retrofit.create(LoginApi::class.java)

fun provideConnectionsApi(retrofit: Retrofit): ConnectionsApi = retrofit.create(ConnectionsApi::class.java)

// Builder-based objects are declared through provider functions; create(::fn) lets the
// compiler plugin resolve the function's parameters from the graph.
val networkModule = module {
    single { create(::provideOkHttpClient) }
    single { create(::provideRetrofit) }
    single { create(::provideLoginApi) }
    single { create(::provideConnectionsApi) }
}