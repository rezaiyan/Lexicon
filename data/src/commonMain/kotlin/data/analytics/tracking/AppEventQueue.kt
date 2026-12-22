package data.analytics.tracking

import app.cash.sqldelight.async.coroutines.awaitAsList
import data.core.database.LexiconQueries
import kotlinx.serialization.json.Json

data class QueuedAppEvent(
    val id: Long,
    val name: String,
    val properties: Map<String, String>,
    val at: Long,
)

interface IAppEventQueue {
    suspend fun add(name: String, properties: Map<String, String>, at: Long)
    suspend fun oldest(limit: Int): List<QueuedAppEvent>
    suspend fun removeUpTo(id: Long)
}

class AppEventQueue(private val queries: LexiconQueries) : IAppEventQueue {

    override suspend fun add(name: String, properties: Map<String, String>, at: Long) {
        queries.insertAppEvent(name, Json.encodeToString(properties), at)
        queries.keepNewestAppEvents(MAX_WAITING)
    }

    override suspend fun oldest(limit: Int): List<QueuedAppEvent> =
        queries.getAppEvents(limit.toLong()).awaitAsList().map {
            QueuedAppEvent(it.id, it.eventName, Json.decodeFromString(it.propertiesJson), it.createdAt)
        }

    override suspend fun removeUpTo(id: Long) {
        queries.deleteAppEventsUpTo(id)
    }

    private companion object {
        /** Someone who never signs in, or stays offline for long, must not fill the phone. */
        const val MAX_WAITING = 1_000L
    }
}
