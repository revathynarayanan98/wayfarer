package app.wayfarer.api.llm

import app.wayfarer.api.config.WayfarerProperties
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdapterWireFormatTest {
    private val mapper = jacksonObjectMapper()
    private val provider = WayfarerProperties.Llm.Provider("key", "test-model", "http://localhost")
    private val call = Part.ToolCall("call_1", "list_budgets", mapper.readTree("{}"))
    private val request = LlmRequest(
        system = "sys",
        messages = listOf(
            Message.user("hi"),
            Message(Role.ASSISTANT, listOf(call)),
            Message(Role.USER, listOf(Part.ToolResult("call_1", "[]"))),
        ),
        tools = listOf(ToolSpec("list_budgets", "List budgets", mapOf("type" to "object"))),
        forceTool = "list_budgets",
    )

    @Test
    fun `anthropic request uses tool_use and tool_result blocks`() {
        val body = AnthropicClient(RestClient.builder(), provider, mapper).toWire(request)
        assertEquals("sys", body["system"].asText())
        assertEquals("tool_use", body["messages"][1]["content"][0]["type"].asText())
        assertEquals("call_1", body["messages"][2]["content"][0]["tool_use_id"].asText())
        assertEquals("list_budgets", body["tool_choice"]["name"].asText())
        assertEquals("object", body["tools"][0]["input_schema"]["type"].asText())
    }

    @Test
    fun `anthropic response maps tool use`() {
        val res = mapper.readTree(
            """{"content":[{"type":"text","text":"Checking"},{"type":"tool_use","id":"t1","name":"list_budgets","input":{}}],"stop_reason":"tool_use"}""",
        )
        val parsed = AnthropicClient(RestClient.builder(), provider, mapper).fromWire(res)
        assertEquals(StopReason.TOOL_USE, parsed.stopReason)
        assertEquals("list_budgets", parsed.toolCalls.single().name)
        assertEquals("Checking", parsed.text)
    }

    @Test
    fun `openai request puts tool results in tool messages`() {
        val body = OpenAiClient(RestClient.builder(), provider, mapper).toWire(request)
        val messages = body["messages"]
        assertEquals("system", messages[0]["role"].asText())
        assertEquals("assistant", messages[2]["role"].asText())
        assertEquals("{}", messages[2]["tool_calls"][0]["function"]["arguments"].asText())
        assertEquals("tool", messages[3]["role"].asText())
        assertEquals("call_1", messages[3]["tool_call_id"].asText())
        assertEquals("list_budgets", body["tool_choice"]["function"]["name"].asText())
    }

    @Test
    fun `openai response parses function arguments`() {
        val res = mapper.readTree(
            """{"choices":[{"finish_reason":"tool_calls","message":{"content":null,"tool_calls":[{"id":"c1","type":"function","function":{"name":"get_spending_summary","arguments":"{\"month\":\"2026-11\"}"}}]}}]}""",
        )
        val parsed = OpenAiClient(RestClient.builder(), provider, mapper).fromWire(res)
        assertEquals(StopReason.TOOL_USE, parsed.stopReason)
        assertEquals("2026-11", parsed.toolCalls.single().input["month"].asText())
        assertTrue(parsed.text.isEmpty())
    }
}
