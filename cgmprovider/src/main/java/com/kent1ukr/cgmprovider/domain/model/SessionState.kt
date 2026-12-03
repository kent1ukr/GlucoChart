package com.kent1ukr.cgmprovider.domain.model

sealed interface SessionState {
    /** The stored session hasn't been checked yet (app start). */
    data object Unknown : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val user: User) : SessionState
}
