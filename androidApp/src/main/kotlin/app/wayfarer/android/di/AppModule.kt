package app.wayfarer.android.di

import android.content.Context
import app.wayfarer.android.BuildConfig
import app.wayfarer.android.offline.OfflinePackManager
import app.wayfarer.android.offline.OfflinePacks
import app.wayfarer.android.offline.AndroidNetworkMonitor
import app.wayfarer.android.offline.NetworkMonitor
import app.wayfarer.android.security.SecureTokenStore
import app.wayfarer.shared.WayfarerShared
import app.wayfarer.shared.data.DatabaseDriverFactory
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.network.WayfarerApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Wires the Kotlin Multiplatform shared module into Hilt. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun shared(@ApplicationContext context: Context, tokens: SecureTokenStore): WayfarerShared =
        WayfarerShared(DatabaseDriverFactory(context), BuildConfig.API_BASE_URL, tokenProvider = { tokens.token() })

    @Provides fun api(shared: WayfarerShared): WayfarerApi = shared.api
    @Provides fun trips(shared: WayfarerShared): TripRepository = shared.trips
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun network(impl: AndroidNetworkMonitor): NetworkMonitor
    @Binds abstract fun packs(impl: OfflinePackManager): OfflinePacks
}
