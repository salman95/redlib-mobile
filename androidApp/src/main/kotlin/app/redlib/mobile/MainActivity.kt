package app.redlib.mobile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redlib.mobile.ui.theme.isAppInDarkTheme
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {

    private val container get() = (application as RedlibApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        (application as RedlibApp).actions.activity = WeakReference(this)
        if (savedInstanceState == null) linkFrom(intent)?.let(container::openLinkFromOutside)

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle()
            val dark = isAppInDarkTheme(settings)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            RedlibMobileApp(container)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        linkFrom(intent)?.let(container::openLinkFromOutside)
    }

    /** Reddit/Redlib links opened or shared from other apps. */
    private fun linkFrom(intent: Intent?): String? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.dataString
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
            Regex("https?://\\S+").find(text)?.value
        }
        else -> null
    }
}
