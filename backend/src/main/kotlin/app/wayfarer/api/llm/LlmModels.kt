package app.wayfarer.api.llm

import com.fasterxml.jackson.databind.JsonNode

/** Provider neutral chat types. Adapters translate these to OpenAI or Anthropic wire formats. */
enum class Role { USER, ASSISTANT }

sealed interface Part {
    data class Text(val text: String) : Part
    data class Image(val base64: String, val mediaType: String) : Part
    data class ToolCall(val id: String, val name: String, val input: JsonNode) : Part
    data class ToolResult(val toolCallId: String, val content: String, val isError: Boolean = false) : Part
}

data class Message(val role: Role, val parts: List<Part>) {
    companion object {
        fun user(text: String) = Message(Role.USER, listOf(Part.Text(text)))
    }
}

/** inputSchema is a JSON Schema object describing the tool's arguments. */
data class ToolSpec(val name: String, val description: String, val inputSchema: Map<String, Any>)

data class LlmRequest(
    val system: String,
    val messages: List<Message>,
    val tools: List<ToolSpec> = emptyList(),
    /** When set, the model must call this tool. Used to force structured JSON output. */
    val forceTool: String? = null,
    val maxTokens: Int = 1024,
    val temperature: Double = 0.2,
)

enum class StopReason { END, TOOL_USE, MAX_TOKENS, OTHER }

data class LlmResponse(val parts: List<Part>, val stopReason: StopReason) {
    val text: String get() = parts.filterIsInstance<Part.Text>().joinToString("") { it.text }
    val toolCalls: List<Part.ToolCall> get() = parts.filterIsInstance<Part.ToolCall>()
}

interface LlmClient {
    val providerName: String
    fun complete(request: LlmRequest): LlmResponse
}
