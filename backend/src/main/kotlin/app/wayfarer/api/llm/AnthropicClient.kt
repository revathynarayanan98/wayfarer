package app.wayfarer.api.llm

import app.wayfarer.api.common.UpstreamException
import app.wayfarer.api.config.WayfarerProperties
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import org.springframework.http.MediaType
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.body

/** Claude via the Messages API. */
class AnthropicClient(
    builder: RestClient.Builder,
    private val config: WayfarerProperties.Llm.Provider,
    private val mapper: ObjectMapper,
) : LlmClient {
    override val providerName = "anthropic"

    private val http = builder.baseUrl(config.baseUrl)
        .defaultHeader("x-api-key", config.apiKey)
        .defaultHeader("anthropic-version", "2023-06-01")
        .build()

    override fun complete(request: LlmRequest): LlmResponse {
        if (config.apiKey.isBlank()) throw UpstreamException("ANTHROPIC_API_KEY is not set")
        val body = toWire(request)
        val res = try {
            http.post().uri("/v1/messages").contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body<JsonNode>()
        } catch (e: RestClientResponseException) {
            throw UpstreamException("Anthropic call failed: ${e.statusCode}", e)
        } ?: throw UpstreamException("Empty Anthropic response")
        return fromWire(res)
    }

    fun toWire(request: LlmRequest): ObjectNode = mapper.createObjectNode().apply {
        put("model", config.model)
        put("max_tokens", request.maxTokens)
        put("temperature", request.temperature)
        put("system", request.system)
        putArray("messages").apply {
            request.messages.forEach { m ->
                addObject().apply {
                    put("role", if (m.role == Role.USER) "user" else "assistant")
                    putArray("content").apply { m.parts.forEach { add(partToWire(it)) } }
                }
            }
        }
        if (request.tools.isNotEmpty()) {
            putArray("tools").apply {
                request.tools.forEach { t ->
                    addObject().put("name", t.name).put("description", t.description)
                        .set<ObjectNode>("input_schema", mapper.valueToTree(t.inputSchema))
                }
            }
        }
        request.forceTool?.let { putObject("tool_choice").put("type", "tool").put("name", it) }
    }

    private fun partToWire(p: Part): ObjectNode = mapper.createObjectNode().apply {
        when (p) {
            is Part.Text -> put("type", "text").put("text", p.text)
            is Part.Image -> {
                put("type", "image")
                putObject("source").put("type", "base64").put("media_type", p.mediaType).put("data", p.base64)
            }
            is Part.ToolCall -> put("type", "tool_use").put("id", p.id).put("name", p.name).set<ObjectNode>("input", p.input)
            is Part.ToolResult -> put("type", "tool_result").put("tool_use_id", p.toolCallId)
                .put("content", p.content).put("is_error", p.isError)
        }
    }

    fun fromWire(res: JsonNode): LlmResponse {
        val parts = res.path("content").mapNotNull { block ->
            when (block.path("type").asText()) {
                "text" -> Part.Text(block.path("text").asText())
                "tool_use" -> Part.ToolCall(block.path("id").asText(), block.path("name").asText(), block.path("input"))
                else -> null
            }
        }
        val stop = when (res.path("stop_reason").asText()) {
            "end_turn", "stop_sequence" -> StopReason.END
            "tool_use" -> StopReason.TOOL_USE
            "max_tokens" -> StopReason.MAX_TOKENS
            else -> StopReason.OTHER
        }
        return LlmResponse(parts, stop)
    }
}
