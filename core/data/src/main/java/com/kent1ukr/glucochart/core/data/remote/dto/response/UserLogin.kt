package com.kent1ukr.glucochart.core.data.remote.dto.response

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * LibreLinkUp is an unofficial API: any field may be missing (e.g. on a region redirect only
 * `redirect` and `region` are returned), so every field is nullable with a null default.
 * Unknown fields are ignored by the Json configuration in ApiJson.
 */

@Serializable
data class UserLogin(
    val status: Int? = null,
    val data: Data? = null,
)

@Serializable
data class Data(
    val user: User? = null,
    val messages: Messages? = null,
    val notifications: Notifications? = null,
    val authTicket: AuthTicket? = null,
    val invitations: JsonElement? = null,
    val trustedDeviceToken: String? = null,
    // Returned instead of the fields above when the account belongs to another region.
    val redirect: Boolean? = null,
    val region: String? = null,
    // With status 4: something the user must accept first, e.g. new terms of use ("tou").
    val step: LoginStep? = null,
    // Reported by community clients with status 920 (app version too old); not seen live yet.
    val minimumVersion: String? = null,
)

@Serializable
data class LoginStep(
    val type: String? = null,
    val componentName: String? = null,
)

@Serializable
data class User(
    val id: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
    val country: String? = null,
    val uiLanguage: String? = null,
    val communicationLanguage: String? = null,
    val accountType: String? = null,
    val uom: String? = null,
    val dateFormat: String? = null,
    val timeFormat: String? = null,
    val emailDay: List<Long>? = null,
    val system: System? = null,
    val details: JsonObject? = null,
    val twoFactor: TwoFactor? = null,
    val created: Long? = null,
    val lastLogin: Long? = null,
    val programs: JsonObject? = null,
    val dateOfBirth: Long? = null,
    val practices: Map<String, Practice>? = null,
    val devices: Map<String, Device>? = null,
    val consents: Consents? = null,
)

@Serializable
data class System(
    val messages: SystemMessages? = null,
)

@Serializable
data class SystemMessages(
    val firstUsePhoenix: Long? = null,
    val firstUsePhoenixReportsDataMerged: Long? = null,
    val lvWebPostRelease: String? = null,
)

@Serializable
data class TwoFactor(
    val primaryMethod: String? = null,
    val primaryValue: String? = null,
    val secondaryMethod: String? = null,
    val secondaryValue: String? = null,
)

@Serializable
data class Practice(
    val id: String? = null,
    val practiceId: String? = null,
    val name: String? = null,
    val address1: String? = null,
    val city: String? = null,
    val state: String? = null,
    val zip: String? = null,
    val phoneNumber: String? = null,
    val records: JsonElement? = null,
)

@Serializable
data class Device(
    val id: String? = null,
    val nickname: String? = null,
    val sn: String? = null,
    val type: Long? = null,
    val uploadDate: Long? = null,
)

@Serializable
data class Consents(
    val llu: Llu? = null,
    val realWorldEvidence: RealWorldEvidence? = null,
)

@Serializable
data class Llu(
    val policyAccept: Long? = null,
    val touAccept: Long? = null,
)

@Serializable
data class RealWorldEvidence(
    val policyAccept: Long? = null,
    val declined: Boolean? = null,
    val history: List<History>? = null,
)

@Serializable
data class History(
    val policyAccept: Long? = null,
    val declined: Boolean? = null,
)

@Serializable
data class Messages(
    val unread: Int? = null,
)

@Serializable
data class Notifications(
    val unresolved: Long? = null,
)

@Serializable
data class AuthTicket(
    val token: String? = null,
    val expires: Long? = null,
    val duration: Long? = null,
)
