package com.kent1ukr.cgmprovider.provider.rest

import com.kent1ukr.cgmprovider.BuildConfig
import com.kent1ukr.cgmprovider.provider.repository.LoginApi
import com.kent1ukr.cgmprovider.provider.rest.utils.GlobalHeadersInterceptor
import com.kent1ukr.cgmprovider.provider.rest.utils.loggingInterceptor
import okhttp3.OkHttpClient
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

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
            .addConverterFactory(GsonConverterFactory.create())
            .client(get())
            .build()
            .create(LoginApi::class.java)
    }
}