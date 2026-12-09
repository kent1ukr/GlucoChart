package com.kent1ukr.glucochart.core.data.remote

/** Facts about the LibreLinkUp servers shared by the login, the interceptors and the repositories. */
object LluServer {
    /** Response `status` when the app version in the `version` header is no longer accepted. */
    const val STATUS_APP_VERSION_TOO_OLD = 920

    // A redirect names the region; it becomes part of a host name, so only short plain names pass.
    private val REGION = Regex("^[a-z0-9]{2,4}$")

    fun isValidRegion(region: String): Boolean = REGION.matches(region)

    /** The regional API host, e.g. `api-eu.libreview.io`; null for an invalid region. */
    fun regionHost(region: String): String? = if (isValidRegion(region)) "api-$region.libreview.io" else null
}
