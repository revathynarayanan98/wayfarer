package app.wayfarer.api.trips

import app.wayfarer.api.common.BadRequestException
import app.wayfarer.api.common.NotFoundException
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

data class TripDto(
    val id: String,
    val destination: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val interests: List<String>,
    val pace: Pace,
    val itinerary: Itinerary,
    val updatedAt: Instant,
)

@Service
class TripService(
    private val trips: TripRepository,
    private val generator: ItineraryGenerator,
    private val mapper: ObjectMapper,
) {
    fun create(userId: UUID, request: TripRequest): TripDto {
        if (request.destination.isBlank()) throw BadRequestException("Destination is required")
        if (request.endDate.isBefore(request.startDate)) throw BadRequestException("The trip ends before it starts")
        if (ChronoUnit.DAYS.between(request.startDate, request.endDate) >= MAX_DAYS) throw BadRequestException("Trips can be at most $MAX_DAYS days")

        // Generate before opening a transaction: the LLM call can take a while.
        val itinerary = generator.generate(request)
        return save(
            Trip(
                userId = userId,
                destination = request.destination.trim(),
                startDate = request.startDate,
                endDate = request.endDate,
                interests = request.interests.joinToString(","),
                pace = request.pace,
                itineraryJson = mapper.writeValueAsString(itinerary),
            ),
        )
    }

    fun list(userId: UUID, updatedSince: Instant?): List<TripDto> =
        (if (updatedSince == null) trips.findByUserIdOrderByStartDateDesc(userId) else trips.findByUserIdAndUpdatedAtAfter(userId, updatedSince))
            .map { it.toDto() }

    fun get(userId: UUID, id: UUID): TripDto = owned(userId, id).toDto()

    fun regenerateDay(userId: UUID, id: UUID, dayNumber: Int, instructions: String): TripDto {
        val trip = owned(userId, id)
        val request = TripRequest(trip.destination, trip.startDate, trip.endDate, trip.interestList(), trip.pace)
        val updated = try {
            generator.regenerateDay(request, trip.itinerary(), dayNumber, instructions)
        } catch (e: IllegalArgumentException) {
            throw BadRequestException(e.message ?: "Invalid day")
        }
        trip.itineraryJson = mapper.writeValueAsString(updated)
        trip.updatedAt = Instant.now()
        return save(trip)
    }

    @Transactional
    fun delete(userId: UUID, id: UUID) = trips.delete(owned(userId, id))

    @Transactional
    fun save(trip: Trip): TripDto = trips.save(trip).toDto()

    private fun owned(userId: UUID, id: UUID): Trip =
        trips.findById(id).orElse(null)?.takeIf { it.userId == userId } ?: throw NotFoundException("Trip not found")

    private fun Trip.interestList() = interests.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    private fun Trip.itinerary(): Itinerary = mapper.readValue(itineraryJson)
    private fun Trip.toDto() = TripDto(id.toString(), destination, startDate, endDate, interestList(), pace, itinerary(), updatedAt)

    companion object { const val MAX_DAYS = 14 }
}
