package app.wayfarer.api.trips

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Lob
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "trips")
class Trip(
    @Id val id: UUID = UUID.randomUUID(),
    @Column(nullable = false) val userId: UUID,
    @Column(nullable = false) val destination: String,
    @Column(nullable = false) val startDate: LocalDate,
    @Column(nullable = false) val endDate: LocalDate,
    @Column(nullable = false) val interests: String,
    @Enumerated(EnumType.STRING) @Column(nullable = false) val pace: Pace,
    @Lob @Column(nullable = false) var itineraryJson: String,
    val createdAt: Instant = Instant.now(),
    var updatedAt: Instant = Instant.now(),
)

interface TripRepository : JpaRepository<Trip, UUID> {
    fun findByUserIdOrderByStartDateDesc(userId: UUID): List<Trip>
    fun findByUserIdAndUpdatedAtAfter(userId: UUID, after: Instant): List<Trip>
}
