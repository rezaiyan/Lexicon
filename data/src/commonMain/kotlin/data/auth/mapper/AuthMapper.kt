package data.auth.mapper

import core.common.Try
import core.common.getOrNull
import data.auth.remote.model.UserDto
import data.storage.UserProfileStorage
import domain.auth.model.AuthUser
import domain.auth.model.SubscriptionStatus
import kotlinx.serialization.json.Json

private val profileJson = Json { ignoreUnknownKeys = true }

internal suspend fun UserProfileStorage.saveUser(user: UserDto) = saveUserProfile(profileJson.encodeToString(user))

/** Null when nothing is stored or an older version stored something unreadable. */
internal fun UserProfileStorage.lastKnownUser(): AuthUser? = Try {
    getUserProfile()?.let { profileJson.decodeFromString<UserDto>(it).toDomain() }
}.getOrNull()

internal fun UserDto.toDomain(): AuthUser {
    return AuthUser(
        id = this.id,
        email = this.email,
        name = this.name,
        // Unknown values from a newer server must not crash login
        subscriptionStatus = SubscriptionStatus.entries.firstOrNull { it.name == this.subscriptionStatus }
            ?: SubscriptionStatus.FREE,
        subscriptionExpiresAt = this.subscriptionExpiresAt,
        currentStreak = this.currentStreak,
        displayAlias = this.displayAlias
    )
}

