package top.lilink.app.ui.navigation

import top.lilink.app.R

/**
 * The shell tabs, in the order the drawer renders them. [route] doubles as the navigation route and
 * as the key the drawer compares against.
 */
enum class TabDestination(
    val route: String,
    val label: String,
    /** Vector drawable resource; tinted by the caller so active/inactive share one asset. */
    val icon: Int,
    /**
     * False for tabs the shell reaches from somewhere other than the drawer: the user center sits
     * behind the header avatar, so it has no row of its own.
     */
    val inDrawer: Boolean = true,
) {
    HOME(Routes.HOME, "首页", R.drawable.ic_tab_home),
    MATCH(Routes.MATCH, "匹配", R.drawable.ic_tab_heart),
    PROFILE(Routes.PROFILE, "资料", R.drawable.ic_tab_profile),
    CENTER(Routes.CENTER, "用户中心", R.drawable.ic_tab_center, inDrawer = false),
    ;

    companion object {
        /** Unknown routes (auth screens, dialogs) keep the home tab lit, mirroring the web shell. */
        fun of(route: String?): TabDestination = entries.firstOrNull { it.route == route } ?: HOME
    }
}
