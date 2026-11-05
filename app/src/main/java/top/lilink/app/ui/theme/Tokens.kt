package top.lilink.app.ui.theme

import androidx.compose.ui.unit.dp

/** Spacing scale mirrored from the web design system (4-based, matches tokens.css gaps). */
object LiLinkSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Xxxl = 32.dp
}

/** Corner radii: pills for actions, 16dp cards, 12dp fields. */
object LiLinkRadius {
    val Field = 12.dp
    val Card = 16.dp
    val Sheet = 24.dp
    val Pill = 999.dp
}

object LiLinkSizes {
    val ButtonHeight = 52.dp
    val FieldHeight = 56.dp
    val TopBarHeight = 56.dp
    val TabBarHeight = 64.dp
    val ScreenPadding = 20.dp
    val ContentMaxWidth = 560.dp
}
