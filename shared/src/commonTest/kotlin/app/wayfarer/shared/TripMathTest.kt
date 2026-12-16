package app.wayfarer.shared

import app.wayfarer.shared.domain.TripMath
import app.wayfarer.shared.model.ItineraryDay
import app.wayfarer.shared.model.Stop
import app.wayfarer.shared.model.StopKind
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TripMathTest {
    private fun stop(time: String, lat: Double, lng: Double, minutes: Int = 60, cost: Int = 0) =
        Stop(time, "s", "d", StopKind.SIGHT, lat, lng, minutes, cost)

    @Test
    fun dayStatsAddUpDistanceTimeAndCost() {
        val day = ItineraryDay(1, LocalDate(2027, 4, 10), "Day", listOf(
            stop("09:00", 38.7114, -9.1300, 90, 0),
            stop("12:30", 38.7071, -9.1458, 60, 20),
            stop("17:30", 38.7094, -9.1474, 45, 5),
        ))
        val stats = TripMath.stats(day)
        assertTrue(stats.distanceKm in 1.5..1.9, "was ${stats.distanceKm}")
        assertEquals(195, stats.stopMinutes)
        assertEquals(25, stats.costUsd)
        assertEquals("18:15", stats.endsAt)
    }

    @Test
    fun boundsArePaddedAndEmptyHasNone() {
        assertNull(TripMath.bounds(emptyList()))
        val b = TripMath.bounds(listOf(stop("09:00", 38.70, -9.20), stop("10:00", 38.72, -9.10)))!!
        assertTrue(b.south < 38.70 && b.north > 38.72 && b.west < -9.20 && b.east > -9.10)
        assertEquals(38.71, b.centerLat, 1e-9)
    }

    @Test
    fun polylineMatchesGooglesReferenceExample() {
        // From Google's "Encoded Polyline Algorithm Format" documentation.
        val encoded = TripMath.encodePolyline(listOf(38.5 to -120.2, 40.7 to -120.95, 43.252 to -126.453))
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", encoded)
    }

    @Test
    fun addMinutesStopsAtMidnight() {
        assertEquals("10:30", TripMath.addMinutes("09:45", 45))
        assertEquals("23:59", TripMath.addMinutes("23:00", 120))
    }
}
