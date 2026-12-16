package app.wayfarer.android

import app.wayfarer.android.offline.NetworkMonitor
import app.wayfarer.android.offline.OfflinePacks
import app.wayfarer.shared.model.Itinerary
import app.wayfarer.shared.model.ItineraryDay
import app.wayfarer.shared.model.Pace
import app.wayfarer.shared.model.Stop
import app.wayfarer.shared.model.StopKind
import app.wayfarer.shared.model.Trip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import java.io.File

class FakeNetwork(online: Boolean = true) : NetworkMonitor {
    val state = MutableStateFlow(online)
    override val isOnline: Flow<Boolean> = state
}

class FakePacks(var image: File? = null) : OfflinePacks {
    val downloads = mutableListOf<String>()
    override fun dayImage(tripId: String, dayNumber: Int) = image
    override fun download(tripId: String) { downloads += tripId }
    override fun isDownloading(tripId: String) = flowOf(false)
    override suspend fun remove(tripId: String) { image = null }
}

object TestTrips {
    val lisbon = Trip(
        id = "t1",
        destination = "Lisbon",
        startDate = LocalDate(2027, 4, 10),
        endDate = LocalDate(2027, 4, 11),
        interests = listOf("food"),
        pace = Pace.BALANCED,
        updatedAt = Instant.parse("2026-12-10T10:00:00Z"),
        itinerary = Itinerary(
            "Tiles and tarts.",
            listOf(
                ItineraryDay(1, LocalDate(2027, 4, 10), "Alfama", listOf(
                    Stop("09:00", "Alfama", "Lanes.", StopKind.SIGHT, 38.7114, -9.1300, 90, 0),
                    Stop("12:30", "Time Out Market", "Lunch.", StopKind.FOOD, 38.7071, -9.1458, 60, 20),
                )),
                ItineraryDay(2, LocalDate(2027, 4, 11), "Belém", listOf(
                    Stop("09:30", "Belém Tower", "Fort.", StopKind.SIGHT, 38.6916, -9.2160, 60, 10),
                )),
            ),
        ),
    )
}
