package app.wayfarer.api.trips

import java.time.LocalDate

object Fixtures {
    val request = TripRequest("Lisbon", LocalDate.of(2027, 4, 10), LocalDate.of(2027, 4, 11), listOf("food", "views"), Pace.BALANCED)

    fun stop(time: String, name: String, lat: Double = 38.711, lng: Double = -9.139) =
        mapOf("time" to time, "name" to name, "description" to "Nice.", "kind" to "SIGHT", "lat" to lat, "lng" to lng, "durationMinutes" to 90, "estimatedCostUsd" to 10)

    fun day(n: Int, date: String, vararg stops: Map<String, Any>) =
        mapOf("dayNumber" to n, "date" to date, "title" to "Day $n", "stops" to stops.toList())

    val validJson = mapOf(
        "summary" to "Two days of tiles, tarts and miradouros.",
        "tips" to listOf("Buy a Viva Viagem card."),
        "days" to listOf(
            day(1, "2027-04-10", stop("09:00", "Alfama", 38.7114, -9.1300), stop("12:30", "Time Out Market", 38.7071, -9.1458), stop("17:30", "Miradouro de Santa Catarina", 38.7094, -9.1474)),
            day(2, "2027-04-11", stop("09:30", "Belém Tower", 38.6916, -9.2160), stop("11:30", "Pastéis de Belém", 38.6975, -9.2032), stop("15:00", "LX Factory", 38.7036, -9.1784)),
        ),
    )
}
