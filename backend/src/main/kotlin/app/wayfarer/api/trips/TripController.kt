package app.wayfarer.api.trips

import app.wayfarer.api.common.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

data class RegenerateRequest(val instructions: String)

@RestController
@RequestMapping("/api/trips")
class TripController(private val service: TripService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal jwt: Jwt, @RequestBody body: TripRequest) = service.create(jwt.userId(), body)

    /** updatedSince lets the app pull only trips that changed since its last sync. */
    @GetMapping
    fun list(@AuthenticationPrincipal jwt: Jwt, @RequestParam updatedSince: Instant?) = service.list(jwt.userId(), updatedSince)

    @GetMapping("/{id}")
    fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID) = service.get(jwt.userId(), id)

    @PostMapping("/{id}/days/{day}/regenerate")
    fun regenerate(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable day: Int, @RequestBody body: RegenerateRequest) =
        service.regenerateDay(jwt.userId(), id, day, body.instructions.take(500))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID) = service.delete(jwt.userId(), id)
}
