package app.wayfarer.shared.domain

import app.wayfarer.shared.model.ItineraryDay
import app.wayfarer.shared.model.Stop
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLngBounds(val south: Double, val west: Double, val north: Double, val east: Double) {
    val centerLat get() = (south + north) / 2
    val centerLng get() = (west + east) / 2
}

/** Plain numbers for the day header: how far you walk or ride, how long the stops take, what it costs. */
data class DayStats(val distanceKm: Double, val stopMinutes: Int, val costUsd: Int, val endsAt: String)

object TripMath {
    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(a: Stop, b: Stop): Double = haversine(a.lat, a.lng, b.lat, b.lng)

    fun haversine(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        fun rad(d: Double) = d * kotlin.math.PI / 180
        val dLat = rad(lat2 - lat1)
        val dLng = rad(lng2 - lng1)
        val h = sin(dLat / 2).pow(2) + cos(rad(lat1)) * cos(rad(lat2)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }

    fun stats(day: ItineraryDay): DayStats {
        val stops = day.stops
        val distance = stops.zipWithNext().sumOf { (a, b) -> distanceKm(a, b) }
        val last = stops.lastOrNull()
        return DayStats(
            distanceKm = (distance * 10).roundToInt() / 10.0,
            stopMinutes = stops.sumOf { it.durationMinutes },
            costUsd = stops.sumOf { it.estimatedCostUsd },
            endsAt = last?.let { addMinutes(it.time, it.durationMinutes) } ?: "",
        )
    }

    /** The box the map camera fits to, padded so markers aren't on the edge. */
    fun bounds(stops: List<Stop>, padFraction: Double = 0.15): LatLngBounds? {
        if (stops.isEmpty()) return null
        var s = 90.0; var n = -90.0; var w = 180.0; var e = -180.0
        stops.forEach { s = min(s, it.lat); n = max(n, it.lat); w = min(w, it.lng); e = max(e, it.lng) }
        val padLat = max((n - s) * padFraction, 0.003)
        val padLng = max((e - w) * padFraction, 0.003)
        return LatLngBounds(s - padLat, w - padLng, n + padLat, e + padLng)
    }

    fun addMinutes(hhmm: String, minutes: Int): String {
        val (h, m) = hhmm.split(":").map { it.toInt() }
        val total = (h * 60 + m + minutes).coerceAtMost(23 * 60 + 59)
        return "${(total / 60).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"
    }

    /**
     * Encodes a route for the Static Maps API (Google's polyline algorithm), so a day's whole
     * route fits in one short URL for the offline pack.
     */
    fun encodePolyline(points: List<Pair<Double, Double>>): String {
        val out = StringBuilder()
        var prevLat = 0
        var prevLng = 0
        for ((lat, lng) in points) {
            val la = (lat * 1e5).roundToInt()
            val ln = (lng * 1e5).roundToInt()
            encodeValue(la - prevLat, out)
            encodeValue(ln - prevLng, out)
            prevLat = la
            prevLng = ln
        }
        return out.toString()
    }

    private fun encodeValue(value: Int, out: StringBuilder) {
        var v = if (value < 0) (value shl 1).inv() else value shl 1
        while (v >= 0x20) {
            out.append(((0x20 or (v and 0x1f)) + 63).toChar())
            v = v shr 5
        }
        out.append((v + 63).toChar())
    }
}
