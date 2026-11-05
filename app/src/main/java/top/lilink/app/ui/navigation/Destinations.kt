package top.lilink.app.ui.navigation

import top.lilink.app.R

/**
 * The four shell tabs, in the order the web tab bar renders them. [route] doubles as the navigation
 * route and as the key the bottom bar compares against.
 */
enum class TabDestination(
    val route: String,
    val label: String,
    /** Vector drawable resource; tinted by the caller so active/inactive share one asset. */
    val icon: Int,
) {
    HOME(Routes.HOME, "首页", R.drawable.ic_tab_home),
    MATCH(Routes.MATCH, "我的匹配", R.drawable.ic_tab_heart),
    PROFILE(Routes.PROFILE, "我的资料", R.drawable.ic_tab_profile),
    CENTER(Routes.CENTER, "用户中心", R.drawable.ic_tab_center),
    ;

    companion object {
        /** Unknown routes (auth screens, dialogs) keep the home tab lit, mirroring the web shell. */
        fun of(route: String?): TabDestination = entries.firstOrNull { it.route == route } ?: HOME
    }
}
