package app.wayfarer.api.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.time.Duration

@Configuration
class HttpClientConfig {
    /** Shared builder with timeouts sized for LLM calls, which can take tens of seconds. */
    @Bean
    fun restClientBuilder(): RestClient.Builder {
        val factory = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(Duration.ofSeconds(10))
            setReadTimeout(Duration.ofSeconds(90))
        }
        return RestClient.builder().requestFactory(factory)
    }
}
