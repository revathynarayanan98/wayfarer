package app.wayfarer.android.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.runtime.key
import app.wayfarer.android.ui.auth.SignInScreen
import app.wayfarer.android.ui.day.DayScreen
import app.wayfarer.android.ui.newtrip.NewTripScreen
import app.wayfarer.android.ui.trip.TripScreen
import app.wayfarer.android.ui.trips.TripsScreen
import kotlinx.serialization.Serializable

@Serializable data object SignInRoute
@Serializable data object TripsRoute
@Serializable data object NewTripRoute
@Serializable data class TripRoute(val id: String)
@Serializable data class DayRoute(val tripId: String, val dayNumber: Int)

/**
 * Type safe navigation inside one SharedTransitionLayout: a trip card grows into the trip screen,
 * and a day card grows into the day's map and timeline.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WayfarerNavHost(signedIn: Boolean) {
    // A fresh back stack when the user signs in or out.
    key(signedIn) {
    val nav = rememberNavController()
    SharedTransitionLayout {
        NavHost(nav, startDestination = if (signedIn) TripsRoute else SignInRoute) {
            composable<SignInRoute> { SignInScreen() }
            composable<TripsRoute> {
                TripsScreen(
                    sharedScope = this@SharedTransitionLayout,
                    animatedScope = this,
                    onOpenTrip = { nav.navigate(TripRoute(it)) },
                    onNewTrip = { nav.navigate(NewTripRoute) },
                )
            }
            composable<NewTripRoute> {
                NewTripScreen(
                    onCreated = { id -> nav.navigate(TripRoute(id)) { popUpTo(TripsRoute) } },
                    onBack = { nav.popBackStack() },
                )
            }
            composable<TripRoute> { entry ->
                TripScreen(
                    sharedScope = this@SharedTransitionLayout,
                    animatedScope = this,
                    onOpenDay = { day -> nav.navigate(DayRoute(entry.toRoute<TripRoute>().id, day)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable<DayRoute> {
                DayScreen(
                    sharedScope = this@SharedTransitionLayout,
                    animatedScope = this,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
    }
}
