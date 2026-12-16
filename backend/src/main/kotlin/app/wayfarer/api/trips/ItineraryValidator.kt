package app.wayfarer.api.trips

import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The model's JSON is checked like any untrusted input. Every problem is written as a short sentence
 * so it can be sent back to the model on a retry.
 */
object ItineraryValidator {
    private const val MAX_KM_FROM_DAY_CENTER = 120.0

    fun validate(itinerary: Itinerary, request: TripRequest): List<String> {
        val errors = mutableListOf<String>()
        val expectedDays = ChronoUnit.DAYS.between(request.startDate, request.endDate).toInt() + 1
        if (itinerary.days.size != expectedDays) errors += "Expected $expectedDays days but got ${itinerary.days.size}."

        val stopRange = when (request.pace) {
            Pace.RELAXED -> 2..4
            Pace.BALANCED -> 3..6
            Pace.PACKED -> 4..8
        }

        itinerary.days.forEachIndexed { index, day ->
            val label = "Day ${index + 1}"
            val expectedDate = request.startDate.plusDays(index.toLong())
            if (day.dayNumber != index + 1) errors += "$label has dayNumber ${day.dayNumber}."
            if (day.date != expectedDate) errors += "$label should be dated $expectedDate, not ${day.date}."
            if (day.stops.size !in stopRange) errors += "$label has ${day.stops.size} stops; a ${request.pace.name.lowercase()} pace needs ${stopRange.first} to ${stopRange.last}."

            var previous: LocalTime? = null
            day.stops.forEachIndexed { i, stop ->
                val where = "$label stop ${i + 1} (${stop.name})"
                val time = try { LocalTime.parse(stop.time) } catch (e: DateTimeParseException) { null }
                if (time == null) errors += "$where has time '${stop.time}', use HH:mm."
                else if (previous != null && !time.isAfter(previous)) errors += "$where is not later than the stop before it."
                previous = time ?: previous
                if (stop.lat !in -90.0..90.0 || stop.lng !in -180.0..180.0) errors += "$where has invalid coordinates."
                if (stop.durationMinutes !in 10..600) errors += "$where has an unrealistic duration of ${stop.durationMinutes} minutes."
                if (stop.name.isBlank()) errors += "$where has no name."
            }

            // A stop far from the rest of the day is usually a hallucinated or wrong coordinate.
            val valid = day.stops.filter { it.lat in -90.0..90.0 && it.lng in -180.0..180.0 }
            if (valid.size >= 2) {
                val centerLat = valid.map { it.lat }.average()
                val centerLng = valid.map { it.lng }.average()
                valid.filter { distanceKm(centerLat, centerLng, it.lat, it.lng) > MAX_KM_FROM_DAY_CENTER }
                    .forEach { errors += "$label stop '${it.name}' is over ${MAX_KM_FROM_DAY_CENTER.toInt()} km from the rest of the day; check its coordinates." }
            }
        }
        return errors
    }

    /** Haversine distance in kilometres. */
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * 6371.0 * asin(sqrt(a))
    }
}
