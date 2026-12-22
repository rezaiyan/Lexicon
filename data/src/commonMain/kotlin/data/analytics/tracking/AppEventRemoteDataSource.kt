package data.analytics.tracking

import core.common.Try
import core.getAppVersion
import core.getPlatformName
import data.core.network.client.ApiClient
import kotlinx.serialization.Serializable

@Serializable
data class TrackEventRequest(
    val eventName: String,
    val properties: Map<String, String>,
    val platform: String,
    val appVersion: String,
    val clientTimestampMs: Long,
)

@Serializable
data class TrackEventsRequest(val events: List<TrackEventRequest>)

interface IAppEventRemoteDataSource {
    suspend fun send(events: List<QueuedAppEvent>): Try<Unit>
}

class AppEventRemoteDataSource(private val apiClient: ApiClient) : IAppEventRemoteDataSource {
    override suspend fun send(events: List<QueuedAppEvent>): Try<Unit> = apiClient.postUnit(
        "/events/batch",
        body = TrackEventsRequest(
            events.map {
                TrackEventRequest(it.name, it.properties, getPlatformName(), getAppVersion(), it.at)
            },
        ),
    )
}
