package app.wayfarer.shared

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.db.WayfarerDatabase
import app.wayfarer.shared.network.WayfarerApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TripRepositoryTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private var online = true
    private var serverTrips = "[]"
    private val sinceSeen = mutableListOf<String?>()
    private val deletes = mutableListOf<String>()
    private var deleteFails = false

    private val engine = MockEngine { req ->
        when {
            !online -> respondError(HttpStatusCode.ServiceUnavailable)
            req.method == HttpMethod.Delete && deleteFails -> respondError(HttpStatusCode.InternalServerError)
            req.method == HttpMethod.Delete -> { deletes += req.url.encodedPath.substringAfterLast('/'); serverTrips = "[]"; respond("", HttpStatusCode.NoContent) }
            req.url.encodedPath.endsWith("/api/trips") -> { sinceSeen += req.url.parameters["updatedSince"]; respond(serverTrips, HttpStatusCode.OK, jsonHeaders) }
            else -> respondError(HttpStatusCode.NotFound)
        }
    }

    private val fixedClock = object : Clock { override fun now() = Instant.parse("2026-12-14T12:00:00Z") }

    private fun repo(dispatcher: kotlinx.coroutines.test.TestDispatcher): TripRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { WayfarerDatabase.Schema.create(it) }
        return TripRepository(WayfarerDatabase(driver), WayfarerApi("http://test", engine) { "t" }, dispatcher, fixedClock)
    }

    @Test
    fun syncPullsEverythingFirstThenOnlyChanges() = runTest {
        val repo = repo(StandardTestDispatcher(testScheduler))
        serverTrips = "[${Samples.tripJson("t1")}, ${Samples.tripJson("t2", destination = "Porto")}]"
        assertEquals(2, repo.sync())
        serverTrips = "[${Samples.tripJson("t1", updatedAt = "2026-12-14T13:00:00Z", destination = "Lisbon and Sintra")}]"
        assertEquals(1, repo.sync())

        assertEquals(listOf(null, "2026-12-14T12:00:00Z"), sinceSeen)
        val trips = repo.observeTrips().first().associateBy { it.id }
        assertEquals("Lisbon and Sintra", trips.getValue("t1").destination)
        assertEquals("Porto", trips.getValue("t2").destination)
        assertEquals(2, trips.getValue("t1").itinerary.days.size)
    }

    @Test
    fun deletingOfflineHidesTheTripAndDropsItsPackThenSyncsLater() = runTest {
        val repo = repo(StandardTestDispatcher(testScheduler))
        serverTrips = "[${Samples.tripJson("t1")}]"
        repo.sync()
        repo.recordPack("t1", dayCount = 2, bytes = 512_000)
        assertEquals(2, repo.observePack("t1").first()?.dayCount)

        online = false
        repo.deleteTrip("t1")
        assertTrue(repo.observeTrips().first().isEmpty())
        assertNull(repo.observePack("t1").first())
        assertTrue(deletes.isEmpty())

        // Back online but the delete fails: the server still lists the trip, and the queued delete must win.
        online = true
        deleteFails = true
        repo.sync()
        assertTrue(repo.observeTrips().first().isEmpty())
        assertTrue(deletes.isEmpty())

        deleteFails = false
        repo.sync()
        assertEquals(listOf("t1"), deletes)
        assertTrue(repo.observeTrips().first().isEmpty())
    }
}
