package app.wayfarer.android

import androidx.lifecycle.SavedStateHandle
import app.wayfarer.android.offline.OfflinePackManager
import app.wayfarer.android.ui.day.DayViewModel
import app.wayfarer.android.ui.day.MapMode
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.model.TripPackInfo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class DayViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val repo = mockk<TripRepository>(relaxed = true).apply {
        every { observeTrip("t1") } returns flowOf(TestTrips.lisbon)
        every { observePack("t1") } returns flowOf(TripPackInfo("t1", Instant.parse("2026-12-10T10:00:00Z"), 2, 1000))
    }
    private val saved = SavedStateHandle(mapOf("tripId" to "t1", "dayNumber" to 1))

    @Test
    fun `uses the live map online and the saved pack image offline`() = runTest {
        val network = FakeNetwork(online = true)
        val image = File("day1.png")
        val vm = DayViewModel(saved, repo, FakePacks(image), network)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals("Alfama", vm.state.value.day?.title)
        assertEquals(MapMode.Live, vm.state.value.map)
        assertEquals(20, vm.state.value.stats?.costUsd)

        network.state.value = false
        assertEquals(MapMode.Saved(image), vm.state.value.map)
    }

    @Test
    fun `reworking a day refreshes its offline maps, and is blocked offline`() = runTest {
        coEvery { repo.regenerateDay("t1", 1, "more parks") } returns TestTrips.lisbon
        val network = FakeNetwork(online = true)
        val packs = FakePacks(File("day1.png"))
        val vm = DayViewModel(saved, repo, packs, network)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.rework("  more parks ")
        coVerify { repo.regenerateDay("t1", 1, "more parks") }
        assertEquals(listOf("t1"), packs.downloads)

        network.state.value = false
        vm.rework("less walking")
        assertEquals("Reworking a day needs a connection.", vm.state.value.error)
        coVerify(exactly = 0) { repo.regenerateDay("t1", 1, "less walking") }
    }

    @Test
    fun `static map url has numbered markers, the encoded route and the key`() {
        val url = OfflinePackManager.staticMapUrl(TestTrips.lisbon.itinerary.days[0], "KEY123")
        assertTrue(url.startsWith("https://maps.googleapis.com/maps/api/staticmap?size=640x400&scale=2"))
        assertTrue(url.contains("label%3A1%7C38.7114%2C-9.13"))
        assertTrue(url.contains("label%3A2%7C38.7071%2C-9.1458"))
        assertTrue(url.contains("enc%3A"))
        assertTrue(url.endsWith("&key=KEY123"))
    }
}
