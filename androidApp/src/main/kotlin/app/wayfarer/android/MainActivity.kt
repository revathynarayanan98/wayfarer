package app.wayfarer.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wayfarer.android.security.SecureTokenStore
import app.wayfarer.android.ui.navigation.WayfarerNavHost
import app.wayfarer.designsystem.theme.WayfarerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var tokens: SecureTokenStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WayfarerTheme {
                val session by tokens.session.collectAsStateWithLifecycle()
                WayfarerNavHost(signedIn = session != null)
            }
        }
    }
}
