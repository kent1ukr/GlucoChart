package com.kent1ukr.glucochart.core.data.remote.interceptor

import com.kent1ukr.glucochart.core.data.remote.LluServer
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Sends requests to the account's regional server. The region comes from a per-request
 * [REGION_HEADER] (the login retry after a redirect, before any session exists) or else from the
 * current session. Requests without a valid region go to the global server unchanged.
 */
class RegionHostInterceptor(private val regionProvider: () -> String?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val explicit = request.header(REGION_HEADER)
        val region = explicit ?: regionProvider()
        val host = region?.let(LluServer::regionHost)
        val builder = request.newBuilder().removeHeader(REGION_HEADER)
        if (host != null) builder.url(request.url.newBuilder().host(host).build())
        return chain.proceed(builder.build())
    }

    companion object {
        const val REGION_HEADER = "Llu-Region"
    }
}
