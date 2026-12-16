package vn.lobie.universemusic.error

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import vn.lobie.universemusic.ui.theme.UniverseMusicTheme

class ErrorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UniverseMusicTheme {
                ErrorScreen()
            }
        }

    }
}