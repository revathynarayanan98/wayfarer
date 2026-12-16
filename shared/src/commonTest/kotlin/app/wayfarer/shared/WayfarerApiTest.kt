package app.wayfarer.shared

import app.wayfarer.shared.model.NewTrip
import app.wayfarer.shared.model.Pace
import app.wayfarer.shared.network.WayfarerApi
import app.wayfarer.shared.network.WayfarerApiException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WayfarerApiTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun createTripSendsTokenAndParsesItinerary() = runTest {
        var sentBody = ""
        var auth: String? = null
        val engine = MockEngine { req ->
            auth = req.headers[HttpHeaders.Authorization]
            sentBody = (req.body as TextContent).text
            respond(Samples.tripJson(), HttpStatusCode.Created, jsonHeaders)
        }
        val api = WayfarerApi("http://test", engine) { "abc" }
        val trip = api.createTrip(NewTrip("Lisbon", LocalDate(2027, 4, 10), LocalDate(2027, 4, 11), listOf("food"), Pace.BALANCED))

        assertEquals("Bearer abc", auth)
        assertTrue(sentBody.contains("\"startDate\":\"2027-04-10\"") && sentBody.contains("\"pace\":\"BALANCED\""), sentBody)
        assertEquals(2, trip.itinerary.days.size)
        assertEquals("Time Out Market", trip.itinerary.days[0].stops[1].name)
    }

    @Test
    fun incrementalPullSendsUpdatedSinceAndErrorsCarryTheServerMessage() = runTest {
        var query: String? = null
        val engine = MockEngine { req ->
            query = req.url.parameters["updatedSince"]
            respond("""{"title":"Bad Request","status":400,"detail":"The trip ends before it starts"}""", HttpStatusCode.BadRequest, jsonHeaders)
        }
        val api = WayfarerApi("http://test", engine) { null }
        val e = assertFailsWith<WayfarerApiException> { api.trips(Instant.parse("2026-12-01T00:00:00Z")) }
        assertEquals("2026-12-01T00:00:00Z", query)
        assertEquals(400, e.status)
        assertEquals("The trip ends before it starts", e.message)
    }
}
