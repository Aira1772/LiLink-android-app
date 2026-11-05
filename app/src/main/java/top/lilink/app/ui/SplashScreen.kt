package top.lilink.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.theme.LiLinkColors

/** Shown while the stored cookie is being validated against `/auth/me`. */
@Composable
fun SplashScreen() {
    Surface(color = LiLinkColors.Canvas, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SplashWordmark()
            LiLinkLoading(text = "正在恢复登录状态…")
        }
    }
}

@Composable
private fun SplashWordmark() {
    androidx.compose.material3.Text(
        text = "LiLink",
        style = MaterialTheme.typography.displaySmall,
        color = LiLinkColors.Ink,
    )
}
