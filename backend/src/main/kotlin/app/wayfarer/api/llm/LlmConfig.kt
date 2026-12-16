package app.wayfarer.api.llm

import app.wayfarer.api.config.WayfarerProperties
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient

/** Picks the LLM adapter from wayfarer.llm.provider so the rest of the app never knows which vendor it talks to. */
@Configuration
class LlmConfig {
    @Bean
    fun llmClient(props: WayfarerProperties, builder: RestClient.Builder, mapper: ObjectMapper): LlmClient =
        when (props.llm.provider.lowercase()) {
            "openai" -> OpenAiClient(builder.clone(), props.llm.openai, mapper)
            "anthropic", "claude" -> AnthropicClient(builder.clone(), props.llm.anthropic, mapper)
            else -> error("Unknown wayfarer.llm.provider '${props.llm.provider}', use openai or anthropic")
        }
}
