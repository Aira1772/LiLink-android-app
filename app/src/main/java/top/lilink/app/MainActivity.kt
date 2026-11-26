package top.lilink.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import top.lilink.app.ui.LiLinkApp
import top.lilink.app.ui.MaintenanceOverlay
import top.lilink.app.ui.theme.AppFont
import top.lilink.app.ui.theme.LiLinkTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LiLinkApplication).container
        val appearance = getSharedPreferences("lilink.appearance", MODE_PRIVATE)

        setContent {
            var font by remember {
                mutableStateOf(AppFont.fromPreference(appearance.getString("font", null)))
            }
            LiLinkTheme(font) {
                // Lets tools/agent/probe.ps1 target nodes by -TapId (testTag -> resource-id),
                // which is far more stable than tapping by visible text.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { testTagsAsResourceId = true },
                ) {
                    LiLinkApp(container, onFontChange = { selected ->
                        appearance.edit().putString("font", selected.preferenceValue).apply()
                        font = selected
                    })
                    // Above the whole navigation host, including the splash: a 503 from `/auth/me`
                    // during cold start is the same maintenance window as one from the home refresh,
                    // and no route should be reachable while the API is closed for upgrades.
                    MaintenanceOverlay(container.maintenance)
                }
            }
        }
    }
}
