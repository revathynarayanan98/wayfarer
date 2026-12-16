package app.wayfarer.android.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.wayfarer.android.security.SecureTokenStore
import app.wayfarer.android.security.Session
import app.wayfarer.designsystem.components.PrimaryButton
import app.wayfarer.designsystem.theme.WayfarerTheme
import app.wayfarer.shared.model.TokenResponse
import app.wayfarer.shared.network.WayfarerApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class SignInState(
    val email: String = "",
    val name: String = "",
    val password: String = "",
    val creatingAccount: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

/** Email and password sign in. The server returns a JWT, which is kept encrypted by SecureTokenStore. */
@HiltViewModel
class SignInViewModel @Inject constructor(
    private val api: WayfarerApi,
    private val tokens: SecureTokenStore,
) : ViewModel() {
    private val _state = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = _state.asStateFlow()

    fun onEmail(v: String) = _state.update { it.copy(email = v, error = null) }
    fun onName(v: String) = _state.update { it.copy(name = v, error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun toggleMode() = _state.update { it.copy(creatingAccount = !it.creatingAccount, error = null) }

    fun submit() {
        val s = _state.value
        run { if (s.creatingAccount) api.register(s.email.trim(), s.name.trim(), s.password) else api.login(s.email.trim(), s.password) }
    }

    private fun run(block: suspend () -> TokenResponse) {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val t = block()
                tokens.save(Session(t.accessToken, t.displayName, Instant.parse(t.expiresAt).epochSecond))
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Something went wrong") }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }
}

@Composable
fun SignInScreen(vm: SignInViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().padding(WayfarerTheme.spacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Wayfarer", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text("Trips planned day by day.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        OutlinedTextField(
            state.email, vm::onEmail, label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        if (state.creatingAccount) {
            OutlinedTextField(state.name, vm::onName, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        OutlinedTextField(
            state.password, vm::onPassword, label = { Text("Password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            supportingText = { if (state.creatingAccount) Text("At least 10 characters") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (state.creatingAccount) "Create account" else "Sign in", vm::submit, loading = state.loading)
        TextButton(onClick = vm::toggleMode) {
            Text(if (state.creatingAccount) "I already have an account" else "New here? Create an account")
        }
    }
}
