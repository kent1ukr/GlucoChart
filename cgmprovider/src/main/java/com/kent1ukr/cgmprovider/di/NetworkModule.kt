package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgmprovider.BuildConfig
import com.kent1ukr.cgmprovider.data.remote.api.ConnectionsApi
import com.kent1ukr.cgmprovider.data.remote.api.LoginApi
import com.kent1ukr.cgmprovider.data.remote.apiJson
import com.kent1ukr.cgmprovider.data.remote.interceptor.GlobalHeadersInterceptor
import com.kent1ukr.cgmprovider.data.repository.AuthTokenProvider
import com.kent1ukr.cgmprovider.data.remote.interceptor.loggingInterceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

// The token comes from the current session (set on login, restored at app start, cleared on
// logout). Requests marked with the "No-Auth" header, such as login itself, are sent without it.
fun provideOkHttpClient(tokenProvider: AuthTokenProvider): OkHttpClient =
    OkHttpClient.Builder()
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