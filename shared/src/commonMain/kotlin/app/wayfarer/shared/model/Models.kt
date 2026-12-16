package app.wayfarer.shared.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable enum class Pace { RELAXED, BALANCED, PACKED }

@Serializable enum class StopKind { SIGHT, FOOD, ACTIVITY, SHOPPING, NATURE, TRANSIT, LODGING }

@Serializable
data class Stop(
    val time: String,
    val name: String,
    val description: String,
    val kind: StopKind,
    val lat: Double,
    val lng: Double,
    val durationMinutes: Int,
    val estimatedCostUsd: Int = 0,
)

@Serializable
data class ItineraryDay(val dayNumber: Int, val date: LocalDate, val title: String, val stops: List<Stop>)

@Serializable
data class Itinerary(val summary: String, val days: List<ItineraryDay>, val tips: List<String> = emptyList())

@Serializable
data class Trip(
    val id: String,
    val destination: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val interests: List<String>,
    val pace: Pace,
    val itinerary: Itinerary,
    val updatedAt: Instant,
)

@Serializable
data class NewTrip(
    val destination: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val interests: List<String>,
    val pace: Pace,
)

@Serializable
data class TokenResponse(val accessToken: String, val expiresAt: String, val userId: String, val displayName: String)

/** What the app knows about a trip's offline pack. */
data class TripPackInfo(val tripId: String, val savedAt: Instant, val dayCount: Int, val bytes: Long)
