package top.lilink.app.ui.components

import android.graphics.Rect
import android.os.Build
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

/**
 * Keyboard inset that also works before Android 11.
 *
 * `imePadding()` only reports a height from API 30 on: on 7.x the window keeps its full height and
 * the keyboard simply covers the form, so a field tapped near the bottom stays hidden and the page
 * does not scroll. The gap between the window and its visible frame is that same number, so read it
 * from there.
 *
 * Applied before `verticalScroll()`, not after: only a shorter viewport lets the focused field be
 * scrolled above the keyboard.
 */
@Composable
fun Modifier.keyboardPadding(): Modifier {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return imePadding()

    val view = LocalView.current
    val density = LocalDensity.current
    var imeHeight by remember { mutableIntStateOf(0) }

    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val visible = Rect()
            view.getWindowVisibleDisplayFrame(visible)
            val covered = view.rootView.height - visible.bottom
            // With the keyboard down the visible frame still stops above the navigation bar, so a
            // bar-high gap is the resting state; anything taller is the keyboard (which covers the
            // bar as well).
            imeHeight = if (covered > view.rootView.height / 5) covered else 0
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }

    return padding(bottom = with(density) { imeHeight.toDp() })
}
