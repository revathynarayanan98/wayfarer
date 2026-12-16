package app.wayfarer.api.trips

import com.fasterxml.jackson.module.kotlin.convertValue
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItineraryValidatorTest {
    private val mapper = jacksonObjectMapper().registerModule(JavaTimeModule())

    @Test
    fun `a good itinerary passes`() {
        val itinerary = mapper.convertValue<Itinerary>(Fixtures.validJson)
        assertEquals(emptyList(), ItineraryValidator.validate(itinerary, Fixtures.request))
    }

    @Test
    fun `catches wrong day count, out of order times and far away stops`() {
        val bad = mapper.convertValue<Itinerary>(
            mapOf(
                "summary" to "x",
                "days" to listOf(
                    Fixtures.day(
                        1, "2027-04-10",
                        Fixtures.stop("14:00", "A"),
                        Fixtures.stop("09:00", "B"),
                        Fixtures.stop("10:00", "Porto by mistake", 41.1579, -8.6291),
                    ),
                ),
            ),
        )
        val errors = ItineraryValidator.validate(bad, Fixtures.request)
        assertTrue(errors.any { it.startsWith("Expected 2 days") }, errors.toString())
        assertTrue(errors.any { it.contains("not later than") }, errors.toString())
        assertTrue(errors.any { it.contains("Porto by mistake") && it.contains("km") }, errors.toString())
    }

    @Test
    fun `haversine distance is about right`() {
        val km = ItineraryValidator.distanceKm(38.7223, -9.1393, 41.1579, -8.6291)
        assertTrue(km in 270.0..280.0, "Lisbon to Porto was $km")
    }
}
