package app.wayfarer.api.trips

import app.wayfarer.api.common.UpstreamException
import app.wayfarer.api.llm.LlmClient
import app.wayfarer.api.llm.LlmRequest
import app.wayfarer.api.llm.Message
import app.wayfarer.api.llm.Part
import app.wayfarer.api.llm.Role
import app.wayfarer.api.llm.ToolSpec
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Asks the LLM for a day by day itinerary through a forced tool call whose input schema is the
 * itinerary shape. The result is parsed and validated; on problems the model gets the exact list
 * of errors and tries again, up to three attempts in total.
 */
@Service
class ItineraryGenerator(private val llm: LlmClient, private val mapper: ObjectMapper) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun generate(request: TripRequest): Itinerary = run(request, describe(request))

    /**
     * Rebuilds one day, e.g. "make day 2 more outdoorsy". Only that day is taken from the new answer,
     * so the model can't quietly change the rest of the trip.
     */
    fun regenerateDay(request: TripRequest, current: Itinerary, dayNumber: Int, instructions: String): Itinerary {
        val day = current.days.firstOrNull { it.dayNumber == dayNumber } ?: throw IllegalArgumentException("No day $dayNumber")
        val prompt = """
            Here is the current trip as JSON:
            ${mapper.writeValueAsString(current)}

            Rewrite only day $dayNumber (${day.date}). Change request: "$instructions".
            Return the full itinerary with every other day unchanged.
        """.trimIndent()
        val updated = run(request, prompt)
        val newDay = updated.days.first { it.dayNumber == dayNumber }
        return current.copy(days = current.days.map { if (it.dayNumber == dayNumber) newDay else it })
    }

    private fun run(request: TripRequest, prompt: String): Itinerary {
        val messages = mutableListOf(Message.user(prompt))
        var lastErrors = emptyList<String>()
        repeat(MAX_ATTEMPTS) { attempt ->
            val response = llm.complete(
                LlmRequest(
                    system = SYSTEM_PROMPT,
                    messages = messages,
                    tools = listOf(TOOL),
                    forceTool = TOOL.name,
                    maxTokens = 4000,
                    temperature = 0.4,
                ),
            )
            val call = response.toolCalls.firstOrNull() ?: throw UpstreamException("The model did not return an itinerary")
            val itinerary = runCatching { mapper.readValue<Itinerary>(mapper.writeValueAsString(call.input)) }.getOrNull()
            lastErrors = if (itinerary == null) listOf("The JSON did not match the schema.") else ItineraryValidator.validate(itinerary, request)
            if (lastErrors.isEmpty()) return itinerary!!

            log.info("Itinerary attempt {} had {} problems", attempt + 1, lastErrors.size)
            messages += Message(Role.ASSISTANT, listOf(call))
            messages += Message(
                Role.USER,
                listOf(Part.ToolResult(call.id, "Fix these problems and call the tool again:\n- " + lastErrors.joinToString("\n- "), isError = true)),
            )
        }
        throw UpstreamException("Couldn't build a valid itinerary: ${lastErrors.take(3).joinToString(" ")}")
    }

    companion object {
        const val MAX_ATTEMPTS = 3

        const val SYSTEM_PROMPT = """You are a careful travel planner. Build realistic day by day itineraries.
Group nearby places on the same day to limit travel time, leave time for meals, and order stops by time.
Use real places with accurate latitude and longitude. Costs are rough per person estimates in USD."""

        fun describe(r: TripRequest) = buildString {
            append("Plan a trip to ${r.destination} from ${r.startDate} to ${r.endDate}. ")
            append("Pace: ${r.pace.name.lowercase()}. ")
            if (r.interests.isNotEmpty()) append("Interests: ${r.interests.joinToString()}. ")
            append("Number the days from 1 and date them in order.")
        }

        private val stopSchema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "time" to mapOf("type" to "string", "description" to "Local start time, HH:mm"),
                "name" to mapOf("type" to "string"),
                "description" to mapOf("type" to "string", "description" to "One or two sentences"),
                "kind" to mapOf("type" to "string", "enum" to StopKind.entries.map { it.name }),
                "lat" to mapOf("type" to "number"),
                "lng" to mapOf("type" to "number"),
                "durationMinutes" to mapOf("type" to "integer"),
                "estimatedCostUsd" to mapOf("type" to "integer"),
            ),
            "required" to listOf("time", "name", "description", "kind", "lat", "lng", "durationMinutes"),
        )

        val TOOL = ToolSpec(
            name = "build_itinerary",
            description = "Return the complete trip itinerary.",
            inputSchema = mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "summary" to mapOf("type" to "string"),
                    "tips" to mapOf("type" to "array", "items" to mapOf("type" to "string")),
                    "days" to mapOf(
                        "type" to "array",
                        "items" to mapOf(
                            "type" to "object",
                            "properties" to mapOf(
                                "dayNumber" to mapOf("type" to "integer"),
                                "date" to mapOf("type" to "string", "description" to "YYYY-MM-DD"),
                                "title" to mapOf("type" to "string"),
                                "stops" to mapOf("type" to "array", "items" to stopSchema),
                            ),
                            "required" to listOf("dayNumber", "date", "title", "stops"),
                        ),
                    ),
                ),
                "required" to listOf("summary", "days"),
            ),
        )
    }
}
