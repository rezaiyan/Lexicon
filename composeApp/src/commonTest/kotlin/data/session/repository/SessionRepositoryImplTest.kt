package data.session.repository

import analytics.IAnalyticsTracker
import core.common.Try
import data.auth.remote.IAuthDataSource
import data.auth.remote.model.AuthResponse
import data.auth.remote.model.UserDto
import data.core.network.error.AuthenticationException
import data.core.network.error.NetworkException
import data.core.network.error.ServerException
import data.storage.SecureStorage
import domain.auth.repository.SessionVerificationResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertEquals

class SessionRepositoryImplTest {

    private val authDataSource = FakeAuthDataSource()
    private val secureStorage = FakeSecureStorage()
    private val analyticsTracker = object : IAnalyticsTracker {
        override fun logScreenView(screenName: String) {}
        override fun logEvent(eventName: String, parameters: Map<String, Any>?) {}
        override fun logWordReviewed(rating: Int, wordLevel: Int, wasCorrect: Boolean) {}
        override fun logReviewSessionStart(cardCount: Int) {}
        override fun logReviewSessionComplete(cardsReviewed: Int, durationMs: Long, perfectCount: Int) {}
        override fun logWordsImported(count: Int, method: String) {}
        override fun logWordMastered(level: Int) {}
        override fun logStreakUpdated(days: Int, isNewRecord: Boolean) {}
        override fun logDailyGoalCompleted(cardsTarget: Int, cardsActual: Int) {}
        override fun logThemeChanged(themeMode: String, isDark: Boolean) {}
        override fun setUserProperty(name: String, value: String) {}
        override fun updateUserProgress(totalWords: Int, matureWords: Int, currentStreak: Int) {}
        override fun logError(error: Throwable, context: String?) {}
        override fun logNonFatalError(message: String, additionalInfo: Map<String, Any>?) {}
    }

    private fun createRepo() = SessionRepositoryImpl(authDataSource, secureStorage, analyticsTracker)

    private val testUserDto = UserDto(
        id = 1L, email = "test@test.com", name = "Test",
        subscriptionStatus = "FREE", subscriptionExpiresAt = null
    )

    @Test
    fun `verifySession returns NotAuthenticated when no access token`() = runTest {
        secureStorage.storedAccessToken = null
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.NotAuthenticated>(result)
    }

    @Test
    fun `verifySession returns NotAuthenticated when access token is blank`() = runTest {
        secureStorage.storedAccessToken = "  "
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.NotAuthenticated>(result)
    }

    @Test
    fun `verifySession returns Valid with user when profile succeeds`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        authDataSource.profileResult = Try.success(testUserDto)
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.Valid>(result)
        assertEquals(1L, result.user.id)
        assertEquals("test@test.com", result.user.email)
    }

    @Test
    fun `verifySession returns Expired and clears tokens on AuthenticationException`() = runTest {
        secureStorage.storedAccessToken = "expired-token"
        authDataSource.profileResult = Try.failure(AuthenticationException("Unauthorized"))
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.Expired>(result)
        assertTrue(secureStorage.tokensCleared)
    }

    @Test
    fun `verifySession returns ServerError on ServerException`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        authDataSource.profileResult = Try.failure(ServerException("Internal server error"))
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.ServerError>(result)
    }

    @Test
    fun `verifySession returns ServerError on NetworkException`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        authDataSource.profileResult = Try.failure(NetworkException("No internet"))
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.ServerError>(result)
    }

    @Test
    fun `verifySession returns ServerError on unknown exception`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        authDataSource.profileResult = Try.failure(RuntimeException("Unknown"))
        val repo = createRepo()

        val result = repo.verifySession()

        assertIs<SessionVerificationResult.ServerError>(result)
    }

    @Test
    fun `verifySession offline returns the user confirmed last time`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        authDataSource.profileResult = Try.success(testUserDto)
        createRepo().verifySession()

        authDataSource.profileResult = Try.failure(NetworkException("No internet"))
        val result = createRepo().verifySession()

        assertIs<SessionVerificationResult.ServerError>(result)
        assertEquals("Test", result.lastKnownUser?.name)
    }

    @Test
    fun `verifySession offline with an unreadable stored profile still returns ServerError`() = runTest {
        secureStorage.storedAccessToken = "valid-token"
        secureStorage.profile = "not json"
        authDataSource.profileResult = Try.failure(NetworkException("No internet"))

        assertEquals(SessionVerificationResult.ServerError(null), createRepo().verifySession())
    }

    private fun assertTrue(value: Boolean) {
        kotlin.test.assertTrue(value)
    }

    // --- Fakes ---

    private class FakeAuthDataSource : IAuthDataSource {
        var profileResult: Try<UserDto> = Try.failure(RuntimeException("not set"))

        override suspend fun authenticateWithGoogle(idToken: String): Try<AuthResponse> =
            Try.failure(RuntimeException("not impl"))

        override suspend fun authenticateWithApple(
            idToken: String,
            fullName: String?,
            appleUserId: String,
            authorizationCode: String?,
        ): Try<AuthResponse> = Try.failure(RuntimeException("not impl"))

        override suspend fun authenticateWithPasskey(responseJson: String): Try<AuthResponse> =
            Try.failure(RuntimeException("not impl"))

        override suspend fun refreshTokens(refreshToken: String): Try<AuthResponse> =
            Try.failure(RuntimeException("not impl"))
        override suspend fun logout(refreshToken: String): Try<Unit> = Try.success(Unit)
        override suspend fun getUserProfile(): Try<UserDto> = profileResult
        override suspend fun deleteAccount(): Try<Unit> = Try.success(Unit)
    }

    private class FakeSecureStorage : SecureStorage {
        var storedAccessToken: String? = null
        var tokensCleared = false

        override suspend fun saveAccessToken(token: String) { storedAccessToken = token }
        override suspend fun saveRefreshToken(token: String) {}
        override fun getAccessToken(): String? = storedAccessToken
        override suspend fun getRefreshToken(): String? = null
        override suspend fun clearTokens() { tokensCleared = true; storedAccessToken = null; profile = null }
        var profile: String? = null
        override suspend fun saveUserProfile(json: String) { profile = json }
        override fun getUserProfile(): String? = profile
        override suspend fun saveTokenExpiresAt(expiresAtMs: Long) {}
        override fun getTokenExpiresAt(): Long = 0L
        override suspend fun hasCompletedOnboarding(): Boolean = false
        override suspend fun markOnboardingCompleted() {}
        override suspend fun clearOnboardingCompleted() {}
        override suspend fun savePushToken(token: String) {}
        override fun getPushToken(): String? = null
        override suspend fun clearPushToken() {}
    }
}
