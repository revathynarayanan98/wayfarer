package app.wayfarer.api.common

import org.springframework.security.oauth2.jwt.Jwt
import java.util.UUID

/** The JWT subject is the user's id. */
fun Jwt.userId(): UUID = UUID.fromString(subject)
