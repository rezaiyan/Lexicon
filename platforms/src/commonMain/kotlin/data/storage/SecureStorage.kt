package data.storage

/**
 * Auth token storage — JWT access/refresh tokens and their expiry.
 */
interface AuthTokenStorage {
    suspend fun saveAccessToken(token: String)
    suspend fun saveRefreshToken(token: String)
    fun getAccessToken(): String?
    suspend fun getRefreshToken(): String?
    suspend fun clearTokens()
    suspend fun saveTokenExpiresAt(expiresAtMs: Long)
    fun getTokenExpiresAt(): Long
}

/**
 * Last known profile of the signed-in user (JSON), so the account still shows without a connection.
 * It belongs to the session: [AuthTokenStorage.clearTokens] removes it too.
 */
interface UserProfileStorage {
    suspend fun saveUserProfile(json: String)
    fun getUserProfile(): String?
}

/**
 * Onboarding completion tracking.
 */
interface OnboardingStorage {
    suspend fun hasCompletedOnboarding(): Boolean
    suspend fun markOnboardingCompleted()

    /** Forgets the completion flag so the next sign-in on this device starts onboarding again. */
    suspend fun clearOnboardingCompleted()
}

/**
 * Push token tracking — the exact token last registered with the backend,
 * so logout can deactivate that token rather than re-querying the platform SDK.
 */
interface PushTokenStorage {
    suspend fun savePushToken(token: String)
    fun getPushToken(): String?
    suspend fun clearPushToken()
}

/**
 * Local device storage for sensitive/session data.
 * Platform-specific implementations use:
 * - Android: EncryptedSharedPreferences
 * - iOS: Keychain
 * - Desktop: Encrypted file
 */
interface SecureStorage : AuthTokenStorage, UserProfileStorage, OnboardingStorage, PushTokenStorage
