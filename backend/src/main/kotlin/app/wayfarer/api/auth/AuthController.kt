package app.wayfarer.api.auth

import app.wayfarer.api.common.BadRequestException
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

data class RegisterRequest(
    @field:Email val email: String,
    @field:NotBlank val displayName: String,
    @field:Size(min = 10, message = "must be at least 10 characters") val password: String,
)

data class LoginRequest(@field:Email val email: String, @field:NotBlank val password: String)

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    private val tokens: TokenService,
) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody body: RegisterRequest): TokenResponse {
        val email = body.email.trim().lowercase()
        if (users.findByEmail(email) != null) throw BadRequestException("An account with this email already exists")
        val user = users.save(
            User(
                email = email,
                displayName = body.displayName.trim(),
                passwordHash = encoder.encode(body.password),
            ),
        )
        return tokens.issue(user)
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody body: LoginRequest): TokenResponse {
        val user = users.findByEmail(body.email.trim().lowercase())
        val hash = user?.passwordHash
        if (user == null || hash == null || !encoder.matches(body.password, hash)) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password")
        }
        return tokens.issue(user)
    }
}
