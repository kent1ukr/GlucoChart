package com.kent1ukr.cgmprovider.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response

class GlobalHeadersInterceptor(
    private val tokenProvider: () -> String?
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val requestBuilder = originalRequest.newBuilder()
        // Add static headers
        requestBuilder
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("product", "llu.android")
            .header("version", "4.2.1")
        
        val noAuth = originalRequest.header("No-Auth") != null
        requestBuilder.removeHeader("No-Auth") // Remove the temporary flag before sending

        if (!noAuth) {
            tokenProvider()?.let { token ->
                requestBuilder.header("Authorization", "Bearer $token")
            }
        }

        val modifiedRequest = requestBuilder.build()
        return chain.proceed(modifiedRequest)
    }
}
