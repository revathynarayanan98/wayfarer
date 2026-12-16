package app.wayfarer.android.ui.day

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wayfarer.android.offline.NetworkMonitor
import app.wayfarer.android.offline.OfflinePacks
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.domain.DayStats
import app.wayfarer.shared.domain.TripMath
import app.wayfarer.shared.model.ItineraryDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** How the day's map is shown: live when online, the saved pack image offline, or nothing. */
sealed interface MapMode {
    data object Live : MapMode
    data class Saved(val image: File) : MapMode
    data object Unavailable : MapMode
}

data class DayState(
    val tripId: String = "",
    val destination: String = "",
    val day: ItineraryDay? = null,
    val stats: DayStats? = null,
    val map: MapMode = MapMode.Unavailable,
    val online: Boolean = true,
    val reworking: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DayViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: TripRepository,
    private val packs: OfflinePacks,
    network: NetworkMonitor,
) : ViewModel() {
    private val tripId: String = checkNotNull(saved["tripId"])
    private val dayNumber: Int = checkNotNull(saved["dayNumber"])
    private val ui = MutableStateFlow(DayState(tripId = tripId))

    val state: StateFlow<DayState> = combine(ui, repo.observeTrip(tripId), repo.observePack(tripId), network.isOnline) { s, trip, _, online ->
        val day = trip?.itinerary?.days?.firstOrNull { it.dayNumber == dayNumber }
        val saved = packs.dayImage(tripId, dayNumber)
        s.copy(
            destination = trip?.destination.orEmpty(),
            day = day,
            stats = day?.let(TripMath::stats),
            online = online,
            map = when {
                online -> MapMode.Live
                saved != null -> MapMode.Saved(saved)
                else -> MapMode.Unavailable
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayState(tripId = tripId))

    /** Asks the LLM to rewrite just this day, e.g. "more outdoors, less walking". */
    fun rework(instructions: String) {
        val text = instructions.trim()
        if (text.isEmpty()) return
        if (!state.value.online) {
            ui.update { it.copy(error = "Reworking a day needs a connection.") }
            return
        }
        ui.update { it.copy(reworking = true, error = null) }
        viewModelScope.launch {
            try {
                repo.regenerateDay(tripId, dayNumber, text)
                // The old map images no longer match the new stops.
                if (packs.dayImage(tripId, dayNumber) != null) packs.download(tripId)
            } catch (e: Exception) {
                ui.update { it.copy(error = e.message ?: "Couldn't rework this day") }
            } finally {
                ui.update { it.copy(reworking = false) }
            }
        }
    }

    fun clearError() = ui.update { it.copy(error = null) }
}
