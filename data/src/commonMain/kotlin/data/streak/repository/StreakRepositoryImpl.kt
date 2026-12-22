package data.streak.repository

import core.common.Try
import core.common.map
import data.streak.remote.IStreakRemoteDataSource
import data.streak.remote.model.StreakResponse
import domain.streak.model.StreakData
import domain.streak.repository.IStreakRepository

class StreakRepositoryImpl(
    private val streakRemoteDataSource: IStreakRemoteDataSource
) : IStreakRepository {

    override suspend fun getStreak(): Try<StreakData> = streakRemoteDataSource.getStreak().map { it.toDomain() }

    override suspend fun recordActivity(count: Int): Try<StreakData> =
        streakRemoteDataSource.recordActivity(count).map { it.toDomain() }

    private fun StreakResponse.toDomain() = StreakData(currentStreak, coveredDays)
}
