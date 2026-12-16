package app.wayfarer.api.llm

import app.wayfarer.api.common.UpstreamException
import app.wayfarer.api.config.WayfarerProperties
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.springframework.http.MediaType
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.body

/** OpenAI via Chat Completions with function calling. */
class OpenAiClient(
    builder: RestClient.Builder,
    private val config: WayfarerProperties.Llm.Provider,
    private val mapper: ObjectMapper,
) : LlmClient {
    override val providerName = "openai"

    private val http = builder.baseUrl(config.baseUrl)
        .defaultHeader("Authorization", "Bearer ${config.apiKey}")
        .build()

    override fun complete(request: LlmRequest): LlmResponse {
        if (config.apiKey.isBlank()) throw UpstreamException("OPENAI_API_KEY is not set")
        val res = try {
            http.post().uri("/v1/chat/completions").contentType(MediaType.APPLICATION_JSON)
                .body(toWire(request)).retrieve().body<JsonNode>()
        } catch (e: RestClientResponseException) {
            throw UpstreamException("OpenAI call failed: ${e.statusCode}", e)
        } ?: throw UpstreamException("Empty OpenAI response")
        return fromWire(res)
    }

    fun toWire(request: LlmRequest): ObjectNode = mapper.createObjectNode().apply {
        put("model", config.model)
        put("max_tokens", request.maxTokens)
        put("temperature", request.temperature)
        val messages = putArray("messages")
        messages.addObject().put("role", "system").put("content", request.system)
        request.messages.forEach { addMessage(messages, it) }
        if (request.tools.isNotEmpty()) {
            putArray("tools").apply {
                request.tools.forEach { t ->
                    addObject().put("type", "function").putObject("function")
                        .put("name", t.name).put("description", t.description)
                        .set<ObjectNode>("parameters", mapper.valueToTree(t.inputSchema))
                }
            }
        }
        request.forceTool?.let {
            putObject("tool_choice").put("type", "function").putObject("function").put("name", it)
        }
    }

    /** OpenAI puts tool calls on the assistant message and each tool result in its own "tool" message. */
    private fun addMessage(out: ArrayNode, m: Message) {
        val results = m.parts.filterIsInstance<Part.ToolResult>()
        results.forEach { r -> out.addObject().put("role", "tool").put("tool_call_id", r.toolCallId).put("content", r.content) }

        val calls = m.parts.filterIsInstance<Part.ToolCall>()
        val content = m.parts.filter { it is Part.Text || it is Part.Image }
        if (content.isEmpty() && calls.isEmpty()) return

        val msg = out.addObject().put("role", if (m.role == Role.USER) "user" else "assistant")
        if (content.isNotEmpty()) {
            msg.putArray("content").apply {
                content.forEach { p ->
                    when (p) {
                        is Part.Text -> addObject().put("type", "text").put("text", p.text)
                        is Part.Image -> addObject().put("type", "image_url").putObject("image_url")
                            .put("url", "data:${p.mediaType};base64,${p.base64}")
                        else -> Unit
                    }
                }
            }
        } else {
            msg.putNull("content")
        }
        if (calls.isNotEmpty()) {
            msg.putArray("tool_calls").apply {
                calls.forEach { c ->
                    addObject().put("id", c.id).put("type", "function").putObject("function")
                        .put("name", c.name).put("arguments", mapper.writeValueAsString(c.input))
                }
            }
        }
    }

    fun fromWire(res: JsonNode): LlmResponse {
        val choice = res.path("choices").path(0)
        val message = choice.path("message")
        val parts = buildList {
            message.path("content").takeIf { it.isTextual && it.asText().isNotBlank() }?.let { add(Part.Text(it.asText())) }
            message.path("tool_calls").forEach { call ->
                val fn = call.path("function")
                add(Part.ToolCall(call.path("id").asText(), fn.path("name").asText(), mapper.readTree(fn.path("arguments").asText("{}"))))
            }
        }
        val stop = when (choice.path("finish_reason").asText()) {
            "stop" -> StopReason.END
            "tool_calls" -> StopReason.TOOL_USE
            "length" -> StopReason.MAX_TOKENS
            else -> if (parts.any { it is Part.ToolCall }) StopReason.TOOL_USE else StopReason.OTHER
        }
        return LlmResponse(parts, stop)
    }
}
