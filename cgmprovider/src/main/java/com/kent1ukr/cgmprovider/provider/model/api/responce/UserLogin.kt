package com.kent1ukr.cgmprovider.provider.model.api.responce

data class UserLogin(
    val status: Int,
    val data: Data,
)

data class Data(
    val user: User,
    val messages: Messages,
    val notifications: Notifications,
    val authTicket: AuthTicket,
    val invitations: String?,
    val trustedDeviceToken: String,
)

data class User(
    val id: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val country: String,
    val uiLanguage: String,
    val communicationLanguage: String,
    val accountType: String,
    val uom: String,
    val dateFormat: String,
    val timeFormat: String,
    val emailDay: List<Long>,
    val system: System,
    val details: Map<String, Any>,
    val twoFactor: TwoFactor,
    val created: Long,
    val lastLogin: Long,
    val programs: Map<String, Any>,
    val dateOfBirth: Long,
    val practices: Map<String, Practice>,
    val devices: Map<String, Device>,
    val consents: Consents,
)

data class System(
    val messages: SystemMessages,
)

data class SystemMessages(
    val firstUsePhoenix: Long,
    val firstUsePhoenixReportsDataMerged: Long,
    val lvWebPostRelease: String,
)

data class TwoFactor(
    val primaryMethod: String,
    val primaryValue: String,
    val secondaryMethod: String,
    val secondaryValue: String,
)

data class Practice(
    val id: String,
    val practiceId: String,
    val name: String,
    val address1: String,
    val city: String,
    val state: String,
    val zip: String,
    val phoneNumber: String,
    val records: Any?,
)

data class Device(
    val id: String,
    val nickname: String,
    val sn: String,
    val type: Long,
    val uploadDate: Long,
)

data class Consents(
    val llu: Llu,
    val realWorldEvidence: RealWorldEvidence,
)

data class Llu(
    val policyAccept: Long,
    val touAccept: Long,
)

data class RealWorldEvidence(
    val policyAccept: Long,
    val declined: Boolean,
    val history: List<History>,
)

data class History(
    val policyAccept: Long,
    val declined: Boolean,
)

data class Messages(
    val unread: Int,
)

data class Notifications(
    val unresolved: Long,
)

data class AuthTicket(
    val token: String,
    val expires: Long,
    val duration: Long,
)
