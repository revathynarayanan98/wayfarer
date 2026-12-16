package app.wayfarer.api.trips

import app.wayfarer.api.llm.FakeLlmClient
import app.wayfarer.api.llm.LlmClient
import app.wayfarer.api.llm.LlmResponse
import app.wayfarer.api.llm.Part
import app.wayfarer.api.llm.StopReason
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
class TripApiTest {
    @TestConfiguration
    class FakeLlmConfig {
        @Bean @Primary fun fakeLlm(): FakeLlmClient = FakeLlmClient()
    }

    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var llm: LlmClient
    private val mapper = jacksonObjectMapper()
    private val fake get() = llm as FakeLlmClient

    private fun toolCall(body: Any) =
        LlmResponse(listOf(Part.ToolCall("call", "build_itinerary", mapper.valueToTree(body))), StopReason.TOOL_USE)

    private fun token(): String {
        val res = mvc.post("/api/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"t-${System.nanoTime()}@test.dev","displayName":"Rev","password":"correct horse battery"}"""
        }.andReturn()
        return "Bearer " + mapper.readTree(res.response.contentAsString)["accessToken"].asText()
    }

    private val tripBody = """{"destination":"Lisbon","startDate":"2027-04-10","endDate":"2027-04-11","interests":["food","views"],"pace":"BALANCED"}"""

    @Test
    fun `bad first answer is retried with the errors, then the trip is saved`() {
        val oneDayOnly = Fixtures.validJson.toMutableMap().apply { put("days", (get("days") as List<*>).take(1)) }
        fake.enqueue(toolCall(oneDayOnly))
        fake.enqueue(toolCall(Fixtures.validJson))
        val auth = token()

        val created = mvc.post("/api/trips") { header("Authorization", auth); contentType = MediaType.APPLICATION_JSON; content = tripBody }
            .andExpect { status { isCreated() } }.andReturn()
        val trip = mapper.readTree(created.response.contentAsString)
        assertEquals(2, trip["itinerary"]["days"].size())

        val retry = fake.requests.last().messages.last().parts.single() as Part.ToolResult
        assertTrue(retry.isError && retry.content.contains("Expected 2 days"))

        mvc.get("/api/trips") { header("Authorization", auth) }
            .andExpect { status { isOk() }; jsonPath("$[0].destination") { value("Lisbon") } }
        // The app's incremental pull: nothing changed after this point.
        mvc.get("/api/trips") { header("Authorization", auth); param("updatedSince", "2999-01-01T00:00:00Z") }
            .andExpect { status { isOk() }; jsonPath("$.length()") { value(0) } }
    }

    @Test
    fun `regenerating a day keeps the other days unchanged`() {
        fake.enqueue(toolCall(Fixtures.validJson))
        val auth = token()
        val id = mapper.readTree(
            mvc.post("/api/trips") { header("Authorization", auth); contentType = MediaType.APPLICATION_JSON; content = tripBody }
                .andReturn().response.contentAsString,
        )["id"].asText()

        // The model also "changes" day 1, which must be ignored.
        @Suppress("UNCHECKED_CAST")
        val days = (Fixtures.validJson["days"] as List<Map<String, Any>>)
        val rewritten = Fixtures.validJson + ("days" to listOf(
            Fixtures.day(1, "2027-04-10", Fixtures.stop("08:00", "Changed", 38.71, -9.14), Fixtures.stop("10:00", "Changed 2", 38.71, -9.14), Fixtures.stop("12:00", "Changed 3", 38.71, -9.14)),
            Fixtures.day(2, "2027-04-11", Fixtures.stop("10:00", "Monsanto Park", 38.7255, -9.1883), Fixtures.stop("13:00", "Gulbenkian Garden", 38.7375, -9.1544), Fixtures.stop("16:00", "Estrela Garden", 38.7136, -9.1593)),
        ))
        fake.enqueue(toolCall(rewritten))

        val res = mvc.post("/api/trips/$id/days/2/regenerate") {
            header("Authorization", auth); contentType = MediaType.APPLICATION_JSON; content = """{"instructions":"more parks"}"""
        }.andExpect { status { isOk() } }.andReturn()
        val itinerary = mapper.readTree(res.response.contentAsString)["itinerary"]
        assertEquals("Alfama", itinerary["days"][0]["stops"][0]["name"].asText())
        assertEquals("Monsanto Park", itinerary["days"][1]["stops"][0]["name"].asText())
        assertEquals(days.size, itinerary["days"].size())
    }

    @Test
    fun `rejects a trip that ends before it starts`() {
        mvc.post("/api/trips") {
            header("Authorization", token()); contentType = MediaType.APPLICATION_JSON
            content = """{"destination":"Lisbon","startDate":"2027-04-10","endDate":"2027-04-01"}"""
        }.andExpect { status { isBadRequest() } }
    }
}
