package app.wayfarer.api.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "wayfarer")
data class WayfarerProperties(val jwt: Jwt, val llm: Llm) {
    data class Jwt(val secret: String, val ttlMinutes: Long = 60)

    data class Llm(val provider: String, val openai: Provider, val anthropic: Provider) {
        data class Provider(val apiKey: String = "", val model: String, val baseUrl: String)
    }
}
