package com.kent1ukr.cgmprovider.provider.rest

import com.kent1ukr.cgmprovider.BuildConfig
import com.kent1ukr.cgmprovider.provider.repository.LoginApi
import com.kent1ukr.cgmprovider.provider.rest.utils.GlobalHeadersInterceptor
import com.kent1ukr.cgmprovider.provider.rest.utils.loggingInterceptor
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Lenient on input because the LibreLinkUp API is unofficial and changes without notice. */
val apiJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

val retrofitClient = module {
   single{
       OkHttpClient.Builder()
           .addInterceptor(
               GlobalHeadersInterceptor {
                   // TODO setAuth
//                SessionManager.getAuthToken()
                   null
               }
           )
           .addInterceptor (loggingInterceptor)
           .build()
   }

    single{
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
            .client(get())
            .build()
            .create(LoginApi::class.java)
    }
}