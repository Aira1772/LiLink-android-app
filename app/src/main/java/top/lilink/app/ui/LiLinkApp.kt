package top.lilink.app.ui

import android.util.Log
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import top.lilink.app.AppContainer
import top.lilink.app.data.auth.SessionState
import top.lilink.app.feature.auth.LoginScreen
import top.lilink.app.feature.auth.LoginViewModel
import top.lilink.app.feature.auth.RegisterScreen
import top.lilink.app.feature.auth.RegisterViewModel
import top.lilink.app.feature.auth.ResetPasswordScreen
import top.lilink.app.feature.auth.ResetPasswordViewModel
import top.lilink.app.feature.center.CenterScreen
import top.lilink.app.feature.center.CenterViewModel
import top.lilink.app.feature.coupons.CouponsScreen
import top.lilink.app.feature.coupons.CouponsViewModel
import top.lilink.app.feature.education.EducationScreen
import top.lilink.app.feature.education.EducationViewModel
import top.lilink.app.feature.home.HomeScreen
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.feature.match.MatchScreen
import top.lilink.app.feature.profile.ProfileScreen
import top.lilink.app.feature.profile.ProfileViewModel
import top.lilink.app.feature.referrals.ReferralsScreen
import top.lilink.app.feature.referrals.ReferralsViewModel
import top.lilink.app.feature.vip.VipScreen
import top.lilink.app.feature.vip.VipViewModel
import top.lilink.app.ui.components.DashboardScaffold
import top.lilink.app.ui.navigation.AuthTransitions
import top.lilink.app.ui.navigation.Routes
import top.lilink.app.ui.navigation.TabDestination
import top.lilink.app.ui.theme.AppFont

@Composable
fun LiLinkApp(container: AppContainer, onFontChange: (AppFont) -> Unit) {
    val navController = rememberNavController()
    var startRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val session by container.session.state.collectAsStateWithLifecycle()

    // Cold start: a live cookie is re-validated before the first frame behind it, so an expired
    // session never flashes the home skeleton. An unreachable server is not a dead session though:
    // with the cookie still stored and a snapshot on disk, the cached home is more useful than a
    // login form the user cannot submit while offline.
    LaunchedEffect(Unit) {
        if (startRoute == null) {
            val user = container.session.restore()
            startRoute = when {
                user != null -> Routes.HOME
                container.session.hasStoredSession() && container.homeRepository.hasCache() -> Routes.HOME
                else -> Routes.LOGIN
            }
        }
    }

    // The session is already invalidated when an authenticated request gets a 401.
    LaunchedEffect(session.generation, startRoute) {
        if (session.active || startRoute == null) return@LaunchedEffect
        val current = navController.currentBackStackEntry?.destination?.route
        navController.clearSavedDashboardTabs()
        if (current != null && !current.startsWith(Routes.LOGIN) &&
            current != Routes.REGISTER && current != Routes.RESET_PASSWORD
        ) {
            val redirect = current.takeIf { session.expired }
            if (redirect != null) Log.d("LiLink.Session", "session expired on $redirect, returning to login")
            navController.navigate(Routes.login(redirect)) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val route = startRoute
    if (route == null) {
        SplashScreen()
        return
    }

    // All four tabs share the same dashboard refresh and session boundary.
    val dashboardViewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    session = container.session,
                    repository = container.homeRepository,
                    reminders = container.reminderScheduler,
                )
            }
        },
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, dashboardViewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            dashboardViewModel.refresh()
            dashboardViewModel.refreshAtReveal()
        }
    }

    // The profile editor owns its own payload (questionnaire + contacts) but must tell the home tab
    // when a save flips the questionnaire from draft to submitted, because that unlock is what
    // enables "报名本周匹配".
    val profileViewModel: ProfileViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    session = container.session,
                    repository = container.profileRepository,
                    onSubmitted = { dashboardViewModel.refresh() },
                )
            }
        },
    )

    NavHost(navController = navController, startDestination = route) {
        composable(
            route = Routes.LOGIN_PATTERN,
            arguments = listOf(
                navArgument(Routes.ARG_REDIRECT) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
            // Login is the bottom of the auth stack: it only ever moves aside for "下一个页面",
            // and comes back slowly from the left when that page is dismissed.
            exitTransition = { AuthTransitions.forwardExit() },
            popEnterTransition = { AuthTransitions.backEnter() },
        ) { entry ->
            val redirect = entry.arguments?.getString(Routes.ARG_REDIRECT)
            LaunchedEffect(redirect) {
                Log.d("LiLink.Session", "login screen opened, redirect=${redirect ?: "none"}")
            }
            val viewModel: LoginViewModel = viewModel(
                factory = viewModelFactory { initializer { LoginViewModel(container.session) } },
            )
            LoginScreen(
                viewModel = viewModel,
                onLoggedIn = {
                    val target = Routes.destination(redirect)
                    Log.d("LiLink.Session", "signed in, continuing to $target (redirect=${redirect ?: "none"})")
                    navController.openSignedIn(target)
                },
                onRegister = { navController.navigate(Routes.REGISTER) },
                onForgotPassword = { navController.navigate(Routes.RESET_PASSWORD) },
            )
        }

        composable(
            route = Routes.REGISTER,
            enterTransition = { AuthTransitions.forwardEnter() },
            popExitTransition = { AuthTransitions.backExit() },
        ) {
            val viewModel: RegisterViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { RegisterViewModel(container.authApi, container.session) }
                },
            )
            RegisterScreen(
                viewModel = viewModel,
                onRegistered = { navController.openSignedIn() },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.RESET_PASSWORD,
            enterTransition = { AuthTransitions.forwardEnter() },
            popExitTransition = { AuthTransitions.backExit() },
        ) {
            val viewModel: ResetPasswordViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { ResetPasswordViewModel(container.authApi, container.session) }
                },
            )
            ResetPasswordScreen(
                viewModel = viewModel,
                onDone = { navController.openSignedIn() },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.HOME) {
            DashboardTab(
                session = session,
                navController = navController,
                viewModel = dashboardViewModel,
                selected = TabDestination.HOME,
            ) { padding ->
                HomeScreen(
                    viewModel = dashboardViewModel,
                    onOpenProfile = { navController.navigateToTab(TabDestination.PROFILE) },
                    onOpenMatch = { navController.navigateToTab(TabDestination.MATCH) },
                    modifier = Modifier.padding(padding),
                )
            }
        }

        composable(Routes.MATCH) {
            DashboardTab(
                session = session,
                navController = navController,
                viewModel = dashboardViewModel,
                selected = TabDestination.MATCH,
            ) { padding ->
                MatchScreen(
                    viewModel = dashboardViewModel,
                    onOpenProfile = { navController.navigateToTab(TabDestination.PROFILE) },
                    modifier = Modifier.padding(padding),
                )
            }
        }

        composable(Routes.PROFILE) {
            DashboardTab(
                session = session,
                navController = navController,
                viewModel = dashboardViewModel,
                selected = TabDestination.PROFILE,
            ) { padding ->
                ProfileScreen(
                    viewModel = profileViewModel,
                    modifier = Modifier.padding(padding),
                )
            }
        }

        composable(Routes.CENTER) {
            val generation = session.generation
            val centerViewModel: CenterViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        CenterViewModel(
                            vipRepository = container.vipRepository,
                            educationRepository = container.educationRepository,
                            couponRepository = container.couponRepository,
                            accountRepository = container.accountRepository,
                            onAccountDeleted = {
                                // The account is gone: drop the cookie and every cache, then leave
                                // the dashboard entirely (popUpTo(0) also clears the auth back stack).
                                if (container.session.clear(generation)) {
                                    navController.navigate(Routes.LOGIN) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                        )
                    }
                },
            )
            DashboardTab(
                session = session,
                navController = navController,
                viewModel = dashboardViewModel,
                selected = TabDestination.CENTER,
            ) { padding ->
                CenterScreen(
                    viewModel = dashboardViewModel,
                    centerViewModel = centerViewModel,
                    onOpenProfile = { navController.navigateToTab(TabDestination.PROFILE) },
                    onOpenCoupons = { navController.navigate(Routes.COUPONS) },
                    onOpenReferrals = { navController.navigate(Routes.REFERRALS) },
                    onOpenVip = { navController.navigate(Routes.VIP) },
                    onOpenEducation = { navController.navigate(Routes.EDUCATION) },
                    onResetPassword = { navController.navigate(Routes.RESET_PASSWORD) },
                    onFontChange = onFontChange,
                    onLogout = {
                        dashboardViewModel.logout {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    modifier = Modifier.padding(padding),
                )
            }
        }

        composable(Routes.COUPONS) {
            val couponsViewModel: CouponsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { CouponsViewModel(container.couponRepository) }
                },
            )
            CouponsScreen(
                viewModel = couponsViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.REFERRALS) {
            val referralsViewModel: ReferralsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { ReferralsViewModel(container.referralRepository) }
                },
            )
            ReferralsScreen(
                viewModel = referralsViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.VIP) {
            val vipViewModel: VipViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { VipViewModel(container.vipRepository) }
                },
            )
            VipScreen(
                viewModel = vipViewModel,
                onBack = { navController.popBackStack() },
                // Advanced filters live in the profile tab's VIP-gated section; leave this page first
                // so the tab stack does not grow a second copy of it.
                onOpenAdvancedFilters = {
                    navController.popBackStack()
                    navController.navigateToTab(TabDestination.PROFILE)
                },
            )
        }

        composable(Routes.EDUCATION) {
            val educationViewModel: EducationViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { EducationViewModel(container.educationRepository) }
                },
            )
            EducationScreen(
                viewModel = educationViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/**
 * Wraps a tab's content in the shared header and tab bar. The scaffold owns the bar insets, so the
 * tab's own list only receives the content padding and stays scrollable underneath the bars.
 */
@Composable
private fun DashboardTab(
    session: SessionState,
    navController: NavHostController,
    viewModel: HomeViewModel,
    selected: TabDestination,
    content: @Composable (PaddingValues) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!session.owns(state.sessionGeneration)) {
        SplashScreen()
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }

    // One-shot confirmations (opted in, withdrew). The message is cleared only after the snackbar
    // has been dismissed, because dropping it earlier would cancel this effect mid-show.
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    DashboardScaffold(
        user = state.user,
        selected = selected,
        onSelectTab = { navController.navigateToTab(it) },
        onOpenUserCenter = { navController.navigateToTab(TabDestination.CENTER) },
        snackbarHostState = snackbarHostState,
        content = content,
    )
}

private fun NavHostController.clearSavedDashboardTabs() {
    // NavHost attaches its graph in a DisposableEffect, which can run *after* the LaunchedEffect
    // above on the first composition. clearBackStack() on a controller without a graph throws
    // "Restore State failed: route home cannot be found from the current destination null",
    // crashing every cold start that lands on login. Nothing was saved before the graph exists,
    // so there is nothing to clear yet.
    if (currentBackStackEntry == null) return
    TabDestination.entries.forEach { clearBackStack(it.route) }
}

private fun NavHostController.openSignedIn(route: String = Routes.HOME) {
    clearSavedDashboardTabs()
    navigate(route) { popUpTo(0) { inclusive = true } }
}

private fun NavHostController.navigateToTab(tab: TabDestination) {
    navigate(tab.route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
