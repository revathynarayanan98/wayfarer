package app.wayfarer.android

import app.cash.turbine.test
import app.wayfarer.android.ui.newtrip.NewTripViewModel
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.model.NewTrip
import app.wayfarer.shared.model.Pace
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class NewTripViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val repo = mockk<TripRepository>()

    @Test
    fun `explains what is missing before calling the server`() = runTest {
        val vm = NewTripViewModel(repo)
        vm.generate()
        assertEquals("Where are you going?", vm.state.value.error)

        vm.onDestination("Lisbon")
        vm.generate()
        assertEquals("Pick your travel dates.", vm.state.value.error)

        vm.onDates(LocalDate(2027, 4, 1), LocalDate(2027, 4, 20))
        vm.generate()
        assertEquals("Trips can be up to 14 days.", vm.state.value.error)
        coVerify(exactly = 0) { repo.createTrip(any()) }
    }

    @Test
    fun `sends a clean request and reports the new trip id`() = runTest {
        coEvery { repo.createTrip(any()) } returns TestTrips.lisbon
        val vm = NewTripViewModel(repo)
        vm.onDestination("  Lisbon ")
        vm.onDates(LocalDate(2027, 4, 10), LocalDate(2027, 4, 11))
        vm.toggleInterest("Views") // off
        vm.toggleInterest("History") // on
        vm.onPace(Pace.RELAXED)
        assertEquals(2, vm.state.value.dayCount)

        vm.created.test {
            vm.generate()
            assertEquals("t1", awaitItem())
        }
        coVerify {
            repo.createTrip(NewTrip("Lisbon", LocalDate(2027, 4, 10), LocalDate(2027, 4, 11), listOf("food", "history"), Pace.RELAXED))
        }
        assertFalse(vm.state.value.generating)
    }
}
