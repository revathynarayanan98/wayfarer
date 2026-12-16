package app.wayfarer.api.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "users")
class User(
    @Id val id: UUID = UUID.randomUUID(),
    @Column(unique = true, nullable = false) val email: String,
    @Column(nullable = false) val displayName: String,
    /** Null for passkey only accounts. */
    var passwordHash: String? = null,
    val createdAt: Instant = Instant.now(),
)

interface UserRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?
}
