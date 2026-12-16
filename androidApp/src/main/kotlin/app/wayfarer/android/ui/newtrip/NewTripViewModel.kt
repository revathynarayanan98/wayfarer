package app.wayfarer.android.ui.newtrip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.model.NewTrip
import app.wayfarer.shared.model.Pace
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import javax.inject.Inject

data class NewTripState(
    val destination: String = "",
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val interests: Set<String> = setOf("Food", "Views"),
    val pace: Pace = Pace.BALANCED,
    val generating: Boolean = false,
    val error: String? = null,
) {
    val dayCount: Int get() = if (start != null && end != null) start.daysUntil(end) + 1 else 0
}

@HiltViewModel
class NewTripViewModel @Inject constructor(private val repo: TripRepository) : ViewModel() {
    private val _state = MutableStateFlow(NewTripState())
    val state: StateFlow<NewTripState> = _state.asStateFlow()

    private val _created = Channel<String>(Channel.BUFFERED)
    /** Emits the new trip's id once the itinerary is ready. */
    val created = _created.receiveAsFlow()

    fun onDestination(v: String) = _state.update { it.copy(destination = v.take(80), error = null) }
    fun onDates(start: LocalDate?, end: LocalDate?) = _state.update { it.copy(start = start, end = end ?: start, error = null) }
    fun onPace(p: Pace) = _state.update { it.copy(pace = p) }
    fun toggleInterest(i: String) = _state.update {
        it.copy(interests = if (i in it.interests) it.interests - i else it.interests + i, error = null)
    }

    /** Returns the problem to show, or null when the form is good to send. */
    fun validate(s: NewTripState = _state.value): String? = when {
        s.destination.isBlank() -> "Where are you going?"
        s.start == null || s.end == null -> "Pick your travel dates."
        s.end < s.start -> "The trip ends before it starts."
        s.dayCount > MAX_DAYS -> "Trips can be up to $MAX_DAYS days."
        s.interests.isEmpty() -> "Pick at least one interest."
        else -> null
    }

    fun generate() {
        val s = _state.value
        validate(s)?.let { problem -> _state.update { it.copy(error = problem) }; return }
        _state.update { it.copy(generating = true, error = null) }
        viewModelScope.launch {
            try {
                val trip = repo.createTrip(NewTrip(s.destination.trim(), s.start!!, s.end!!, s.interests.map { it.lowercase() }.sorted(), s.pace))
                _created.send(trip.id)
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Couldn't build the itinerary") }
            } finally {
                _state.update { it.copy(generating = false) }
            }
        }
    }

    companion object {
        const val MAX_DAYS = 14
        val INTEREST_OPTIONS = listOf("Food", "History", "Art", "Nature", "Views", "Nightlife", "Shopping", "Coffee", "Architecture", "Hiking")
    }
}
