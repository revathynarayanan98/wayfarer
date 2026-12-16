package app.wayfarer.shared

object Samples {
    fun tripJson(id: String = "t1", updatedAt: String = "2026-12-10T10:00:00Z", destination: String = "Lisbon") = """
        {"id":"$id","destination":"$destination","startDate":"2027-04-10","endDate":"2027-04-11","interests":["food","views"],
         "pace":"BALANCED","updatedAt":"$updatedAt",
         "itinerary":{"summary":"Tiles and tarts.","tips":["Buy a Viva Viagem card."],"days":[
           {"dayNumber":1,"date":"2027-04-10","title":"Alfama","stops":[
             {"time":"09:00","name":"Alfama","description":"Lanes.","kind":"SIGHT","lat":38.7114,"lng":-9.1300,"durationMinutes":90,"estimatedCostUsd":0},
             {"time":"12:30","name":"Time Out Market","description":"Lunch.","kind":"FOOD","lat":38.7071,"lng":-9.1458,"durationMinutes":60,"estimatedCostUsd":20}]},
           {"dayNumber":2,"date":"2027-04-11","title":"Belém","stops":[
             {"time":"09:30","name":"Belém Tower","description":"Fort.","kind":"SIGHT","lat":38.6916,"lng":-9.2160,"durationMinutes":60,"estimatedCostUsd":10}]}]}}
    """.trimIndent()
}
