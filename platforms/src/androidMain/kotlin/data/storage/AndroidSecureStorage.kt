package data.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Android implementation using EncryptedSharedPreferences
 */
@Suppress("TooManyFunctions") // one small getter or setter per stored key
class AndroidSecureStorage(context: Context) : SecureStorage {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "vokab_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    override suspend fun saveAccessToken(token: String) {
        sharedPreferences.edit { putString(KEY_ACCESS_TOKEN, token) }
    }

    override suspend fun saveRefreshToken(token: String) {
        sharedPreferences.edit { putString(KEY_REFRESH_TOKEN, token) }
    }

    override fun getAccessToken(): String? {
        return sharedPreferences.getString(KEY_ACCESS_TOKEN, null)
    }

    override suspend fun getRefreshToken(): String? {
        return sharedPreferences.getString(KEY_REFRESH_TOKEN, null)
    }

    override suspend fun clearTokens() {
        sharedPreferences.edit {
            remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_TOKEN_EXPIRES_AT)
                .remove(KEY_USER_PROFILE)
        }
    }

    override suspend fun saveUserProfile(json: String) {
        sharedPreferences.edit { putString(KEY_USER_PROFILE, json) }
    }

    override fun getUserProfile(): String? = sharedPreferences.getString(KEY_USER_PROFILE, null)

    override suspend fun saveTokenExpiresAt(expiresAtMs: Long) {
        sharedPreferences.edit { putLong(KEY_TOKEN_EXPIRES_AT, expiresAtMs) }
    }

    override fun getTokenExpiresAt(): Long {
        return sharedPreferences.getLong(KEY_TOKEN_EXPIRES_AT, 0L)
    }

    override suspend fun hasCompletedOnboarding(): Boolean {
        return sharedPreferences.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    override suspend fun markOnboardingCompleted() {
        sharedPreferences.edit { putBoolean(KEY_ONBOARDING_COMPLETED, true) }
    }

    override suspend fun clearOnboardingCompleted() {
        sharedPreferences.edit { remove(KEY_ONBOARDING_COMPLETED) }
    }

    override suspend fun savePushToken(token: String) {
        sharedPreferences.edit { putString(KEY_PUSH_TOKEN, token) }
    }

    override fun getPushToken(): String? {
        return sharedPreferences.getString(KEY_PUSH_TOKEN, null)
    }

    override suspend fun clearPushToken() {
        sharedPreferences.edit { remove(KEY_PUSH_TOKEN) }
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_TOKEN_EXPIRES_AT = "token_expires_at"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_USER_PROFILE = "user_profile"
        private const val KEY_PUSH_TOKEN = "push_token"
    }
}


