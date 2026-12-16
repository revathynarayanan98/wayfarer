package app.wayfarer.api.auth

import app.wayfarer.api.config.WayfarerProperties
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.time.Instant
import java.time.temporal.ChronoUnit

data class TokenResponse(val accessToken: String, val expiresAt: Instant, val userId: String, val displayName: String)

@Service
class TokenService(private val encoder: JwtEncoder, private val props: WayfarerProperties) {
    fun issue(user: User): TokenResponse {
        val now = Instant.now()
        val expires = now.plus(props.jwt.ttlMinutes, ChronoUnit.MINUTES)
        val claims = JwtClaimsSet.builder()
            .issuer("wayfarer")
            .subject(user.id.toString())
            .issuedAt(now)
            .expiresAt(expires)
            .claim("name", user.displayName)
            .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        val token = encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
        return TokenResponse(token, expires, user.id.toString(), user.displayName)
    }
}
