package app.wayfarer.shared.network

import app.wayfarer.shared.model.NewTrip
import app.wayfarer.shared.model.TokenResponse
import app.wayfarer.shared.model.Trip
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class WayfarerApiException(val status: Int, message: String) : Exception(message)

/** Every Wayfarer endpoint in one place, shared by Android and iOS. */
class WayfarerApi(
    baseUrl: String,
    engine: HttpClientEngine,
    private val tokenProvider: suspend () -> String?,
) {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

    private val client = HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json(json) }
        // Building an itinerary waits on the LLM, which can take a while.
        install(HttpTimeout) { requestTimeoutMillis = 120_000 }
        defaultRequest {
            url(baseUrl.trimEnd('/') + "/")
            contentType(ContentType.Application.Json)
        }
    }

    private suspend fun HttpRequestBuilder.auth() {
        tokenProvider()?.let { bearerAuth(it) }
    }

    private suspend inline fun <T> call(block: () -> T): T = try {
        block()
    } catch (e: ResponseException) {
        val text = runCatching { e.response.bodyAsText() }.getOrDefault("")
        val detail = Regex("\"detail\"\\s*:\\s*\"([^\"]*)\"").find(text)?.groupValues?.get(1)
        throw WayfarerApiException(e.response.status.value, detail ?: "Request failed (${e.response.status.value})")
    }

    @Serializable private data class Register(val email: String, val displayName: String, val password: String)
    @Serializable private data class Login(val email: String, val password: String)
    @Serializable private data class Regenerate(val instructions: String)

    suspend fun register(email: String, name: String, password: String): TokenResponse = call {
        client.post("api/auth/register") { setBody(Register(email, name, password)) }.body()
    }

    suspend fun login(email: String, password: String): TokenResponse = call {
        client.post("api/auth/login") { setBody(Login(email, password)) }.body()
    }

    suspend fun trips(updatedSince: Instant? = null): List<Trip> = call {
        client.get("api/trips") { auth(); updatedSince?.let { parameter("updatedSince", it.toString()) } }.body()
    }

    suspend fun trip(id: String): Trip = call { client.get("api/trips/$id") { auth() }.body() }

    suspend fun createTrip(input: NewTrip): Trip = call { client.post("api/trips") { auth(); setBody(input) }.body() }

    suspend fun regenerateDay(tripId: String, dayNumber: Int, instructions: String): Trip = call {
        client.post("api/trips/$tripId/days/$dayNumber/regenerate") { auth(); setBody(Regenerate(instructions)) }.body()
    }

    suspend fun deleteTrip(id: String): Unit = call { client.delete("api/trips/$id") { auth() } }
}
