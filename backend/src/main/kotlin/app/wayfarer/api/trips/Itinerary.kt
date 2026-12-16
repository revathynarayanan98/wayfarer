package app.wayfarer.api.trips

import java.time.LocalDate

enum class Pace { RELAXED, BALANCED, PACKED }

enum class StopKind { SIGHT, FOOD, ACTIVITY, SHOPPING, NATURE, TRANSIT, LODGING }

/** The structured itinerary the LLM must return. Stored as JSON on the trip. */
data class Itinerary(
    val summary: String,
    val days: List<ItineraryDay>,
    val tips: List<String> = emptyList(),
)

data class ItineraryDay(
    val dayNumber: Int,
    val date: LocalDate,
    val title: String,
    val stops: List<Stop>,
)

data class Stop(
    /** 24 hour local time, HH:mm */
    val time: String,
    val name: String,
    val description: String,
    val kind: StopKind,
    val lat: Double,
    val lng: Double,
    val durationMinutes: Int,
    val estimatedCostUsd: Int = 0,
)

data class TripRequest(
    val destination: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val interests: List<String> = emptyList(),
    val pace: Pace = Pace.BALANCED,
)
