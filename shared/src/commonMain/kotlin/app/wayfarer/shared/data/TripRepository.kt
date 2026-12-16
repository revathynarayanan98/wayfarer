package app.wayfarer.shared.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import app.wayfarer.shared.db.TripEntity
import app.wayfarer.shared.db.TripPack
import app.wayfarer.shared.db.WayfarerDatabase
import app.wayfarer.shared.model.Itinerary
import app.wayfarer.shared.model.NewTrip
import app.wayfarer.shared.model.Pace
import app.wayfarer.shared.model.Trip
import app.wayfarer.shared.model.TripPackInfo
import app.wayfarer.shared.network.WayfarerApi
import app.wayfarer.shared.network.WayfarerApiException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/**
 * Offline first: screens only read the local database. Trips are pulled incrementally
 * (only what changed since the last sync), and deletes made offline are queued and pushed later.
 * Creating or rewriting a trip needs the server because the LLM runs there.
 */
class TripRepository(
    private val db: WayfarerDatabase,
    private val api: WayfarerApi,
    private val io: CoroutineDispatcher,
    private val clock: Clock = Clock.System,
) {
    private val q = db.wayfarerQueries
    private val json = api.json

    fun observeTrips(): Flow<List<Trip>> = q.selectTrips().asFlow().mapToList(io).map { rows -> rows.map { it.toModel() } }

    fun observeTrip(id: String): Flow<Trip?> = q.selectTrip(id).asFlow().mapToOneOrNull(io).map { it?.toModel() }

    fun observePack(tripId: String): Flow<TripPackInfo?> =
        q.selectPack(tripId).asFlow().mapToOneOrNull(io).map { it?.toInfo() }

    fun observePacks(): Flow<Map<String, TripPackInfo>> =
        q.selectPacks().asFlow().mapToList(io).map { rows -> rows.associate { it.tripId to it.toInfo() } }

    suspend fun createTrip(input: NewTrip): Trip = withContext(io) {
        api.createTrip(input).also { q.upsertTrip(it.toEntity()) }
    }

    suspend fun regenerateDay(tripId: String, dayNumber: Int, instructions: String): Trip = withContext(io) {
        api.regenerateDay(tripId, dayNumber, instructions).also { q.upsertTrip(it.toEntity()) }
    }

    /** Hides the trip right away; the server delete happens now if online, otherwise on the next sync. */
    suspend fun deleteTrip(id: String) = withContext(io) {
        db.transaction {
            q.markDeleted(id)
            q.deletePack(id)
        }
        runCatching { pushDeletes() }
    }

    /** Pushes queued deletes, then pulls trips changed since the last pull. Returns how many trips changed. */
    suspend fun sync(): Int = withContext(io) {
        pushDeletes()
        val since = q.getState(LAST_PULL).executeAsOneOrNull()?.let(Instant::parse)
        val startedAt = clock.now()
        val changed = api.trips(since)
        val pending = q.selectPendingDeletes().executeAsList().toSet()
        db.transaction {
            changed.filterNot { it.id in pending }.forEach { q.upsertTrip(it.toEntity()) }
            q.setState(LAST_PULL, startedAt.toString())
        }
        changed.size
    }

    /** Each delete is tried on its own; one that fails stays queued and the rest still go through. */
    private suspend fun pushDeletes() {
        for (id in q.selectPendingDeletes().executeAsList()) {
            val done = try {
                api.deleteTrip(id)
                true
            } catch (e: WayfarerApiException) {
                e.status == 404 // already gone on the server is fine
            } catch (e: Exception) {
                false
            }
            if (done) q.deleteTrip(id)
        }
    }

    fun recordPack(tripId: String, dayCount: Int, bytes: Long) =
        q.upsertPack(TripPack(tripId, clock.now().toString(), dayCount.toLong(), bytes))

    fun removePack(tripId: String) = q.deletePack(tripId)

    /** Signing out clears everything that belongs to the account. */
    fun clearAll() = db.transaction {
        q.selectTrips().executeAsList().forEach { q.deleteTrip(it.id) }
        q.selectPendingDeletes().executeAsList().forEach { q.deleteTrip(it) }
        q.selectPacks().executeAsList().forEach { q.deletePack(it.tripId) }
        q.setState(LAST_PULL, Instant.DISTANT_PAST.toString())
    }

    private fun TripEntity.toModel() = Trip(
        id = id,
        destination = destination,
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
        interests = interests.split(",").filter { it.isNotBlank() },
        pace = runCatching { Pace.valueOf(pace) }.getOrDefault(Pace.BALANCED),
        itinerary = json.decodeFromString(Itinerary.serializer(), itineraryJson),
        updatedAt = Instant.parse(updatedAt),
    )

    private fun Trip.toEntity() = TripEntity(
        id = id,
        destination = destination,
        startDate = startDate.toString(),
        endDate = endDate.toString(),
        interests = interests.joinToString(","),
        pace = pace.name,
        itineraryJson = json.encodeToString(Itinerary.serializer(), itinerary),
        updatedAt = updatedAt.toString(),
        pendingDelete = 0,
    )

    private fun TripPack.toInfo() = TripPackInfo(tripId, Instant.parse(savedAt), dayCount.toInt(), bytes)

    private companion object { const val LAST_PULL = "lastPull" }
}
