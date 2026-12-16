package app.wayfarer.api.llm

/** Returns scripted responses in order and records every request it saw. */
class FakeLlmClient(vararg responses: LlmResponse) : LlmClient {
    override val providerName = "fake"
    private val queue = ArrayDeque(responses.toList())
    val requests = mutableListOf<LlmRequest>()

    fun enqueue(response: LlmResponse) = queue.addLast(response)

    override fun complete(request: LlmRequest): LlmResponse {
        requests += request
        return queue.removeFirstOrNull() ?: error("FakeLlmClient ran out of scripted responses")
    }
}
