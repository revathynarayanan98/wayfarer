package app.wayfarer.android.offline

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.wayfarer.android.BuildConfig
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.domain.TripMath
import app.wayfarer.shared.model.ItineraryDay
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** What screens need from offline packs, kept as an interface so view models can be tested without Android. */
interface OfflinePacks {
    fun dayImage(tripId: String, dayNumber: Int): File?
    fun download(tripId: String)
    fun isDownloading(tripId: String): Flow<Boolean>
    suspend fun remove(tripId: String)
}

/**
 * An offline trip pack is the itinerary (already cached in SQLDelight) plus one map image per day
 * with numbered markers and the day's route drawn on it, so the trip still reads well with no signal.
 * Downloads run in WorkManager, so they finish even if the user leaves the app.
 */
@Singleton
class OfflinePackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trips: TripRepository,
) : OfflinePacks {
    private val work get() = WorkManager.getInstance(context)

    fun packDir(tripId: String) = File(context.filesDir, "packs/$tripId")

    override fun dayImage(tripId: String, dayNumber: Int): File? =
        File(packDir(tripId), "day$dayNumber.png").takeIf { it.exists() }

    override fun download(tripId: String) {
        val request = OneTimeWorkRequestBuilder<PackWorker>()
            .setInputData(workDataOf(PackWorker.TRIP_ID to tripId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresStorageNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .addTag(tag(tripId))
            .build()
        work.enqueueUniqueWork(tag(tripId), ExistingWorkPolicy.REPLACE, request)
    }

    override fun isDownloading(tripId: String): Flow<Boolean> =
        work.getWorkInfosForUniqueWorkFlow(tag(tripId)).map { infos -> infos.any { !it.state.isFinished } }

    override suspend fun remove(tripId: String) = withContext(Dispatchers.IO) {
        work.cancelUniqueWork(tag(tripId))
        packDir(tripId).deleteRecursively()
        trips.removePack(tripId)
    }

    internal suspend fun build(tripId: String) = withContext(Dispatchers.IO) {
        val trip = trips.observeTrip(tripId).first() ?: return@withContext
        val dir = packDir(tripId).apply { mkdirs() }
        var bytes = 0L
        trip.itinerary.days.forEach { day ->
            val file = File(dir, "day${day.dayNumber}.png")
            val conn = URL(staticMapUrl(day, BuildConfig.MAPS_API_KEY)).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                check(conn.responseCode == 200) { "Map image failed (${conn.responseCode})" }
                conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
            } finally {
                conn.disconnect()
            }
            bytes += file.length()
        }
        trips.recordPack(tripId, trip.itinerary.days.size, bytes)
    }

    private fun tag(tripId: String) = "pack-$tripId"

    companion object {
        /** Google Static Maps: numbered markers for each stop and the route as an encoded polyline. */
        fun staticMapUrl(day: ItineraryDay, apiKey: String, width: Int = 640, height: Int = 400): String {
            fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
            val markers = day.stops.mapIndexed { i, s ->
                "&markers=" + enc("color:0x0C8599|label:${(i + 1).coerceAtMost(9)}|${s.lat},${s.lng}")
            }.joinToString("")
            val path = TripMath.encodePolyline(day.stops.map { it.lat to it.lng })
            return "https://maps.googleapis.com/maps/api/staticmap?size=${width}x$height&scale=2" +
                markers + "&path=" + enc("color:0x0C8599CC|weight:5|enc:$path") + "&key=" + enc(apiKey)
        }
    }
}

@HiltWorker
class PackWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val packs: OfflinePackManager,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val tripId = inputData.getString(TRIP_ID) ?: return Result.failure()
        return try {
            packs.build(tripId)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object { const val TRIP_ID = "tripId" }
}

