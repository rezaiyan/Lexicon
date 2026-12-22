package domain.auth.repository

import domain.auth.model.AuthUser

interface ISessionRepository {
    suspend fun verifySession(): SessionVerificationResult
}

sealed class SessionVerificationResult {
    data class Valid(val user: AuthUser) : SessionVerificationResult()
    data object Expired : SessionVerificationResult()
    data object NotAuthenticated : SessionVerificationResult()
    /** The server could not confirm the session (offline, outage); [lastKnownUser] is who was signed in. */
    data class ServerError(val lastKnownUser: AuthUser? = null) : SessionVerificationResult()
}



