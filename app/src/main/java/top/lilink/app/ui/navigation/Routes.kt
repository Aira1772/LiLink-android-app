package top.lilink.app.ui.navigation

/**
 * Single place for route strings; typo'd routes fail at compile time instead of at runtime.
 *
 * The four dashboard routes mirror the web shell tabs (`apps/web/.../AppShell.tsx`), so the bottom
 * bar and the URL structure stay conceptually identical.
 */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val RESET_PASSWORD = "reset-password"

    const val HOME = "home"
    const val MATCH = "match"
    const val PROFILE = "profile"
    const val CENTER = "center"

    /** Full-screen pages pushed from the account tab (no tab bar, back arrow in the top bar). */
    const val COUPONS = "coupons"
    const val REFERRALS = "referrals"
    const val VIP = "vip"
    const val EDUCATION = "education"

    /**
     * Login carries the page the user was on when the session died, so a 401 in the middle of a
     * screen does not silently drop them at the root. The argument is optional: plain [LOGIN]
     * (start destination, or a manual sign-out) still matches this pattern.
     */
    const val ARG_REDIRECT = "redirect"
    const val LOGIN_PATTERN = "$LOGIN?$ARG_REDIRECT={$ARG_REDIRECT}"

    /** Targets a redirect may point at; keeps a hand-typed route from opening anything unexpected. */
    private val REDIRECT_TARGETS = setOf(HOME, MATCH, PROFILE, CENTER)

    /** Routes that live inside the dashboard shell (header + tab bar). */
    val DASHBOARD_ROUTES = REDIRECT_TARGETS

    fun login(redirect: String? = null): String =
        if (redirect != null && redirect in REDIRECT_TARGETS) {
            "$LOGIN?$ARG_REDIRECT=$redirect"
        } else {
            LOGIN
        }

    /** Where a successful sign-in goes: the remembered page when it is one we know, else home. */
    fun destination(redirect: String?): String =
        if (redirect != null && redirect in REDIRECT_TARGETS) redirect else HOME
}
