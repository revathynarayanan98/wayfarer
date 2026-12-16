package app.wayfarer.shared

import app.wayfarer.shared.data.DatabaseDriverFactory
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.db.WayfarerDatabase
import app.wayfarer.shared.network.WayfarerApi
import app.wayfarer.shared.network.platformHttpEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** One entry point the Android app (via Hilt) or an iOS app can create. */
class WayfarerShared(
    driverFactory: DatabaseDriverFactory,
    baseUrl: String,
    tokenProvider: suspend () -> String?,
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    val api = WayfarerApi(baseUrl, platformHttpEngine(), tokenProvider)
    val database = WayfarerDatabase(driverFactory.create())
    val trips = TripRepository(database, api, io)
}
