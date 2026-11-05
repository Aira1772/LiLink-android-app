package top.lilink.app.ui

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import top.lilink.app.AppContainer
import top.lilink.app.feature.auth.LoginScreen
import top.lilink.app.feature.auth.LoginViewModel
import top.lilink.app.feature.auth.RegisterScreen
import top.lilink.app.feature.auth.RegisterViewModel
import top.lilink.app.feature.auth.ResetPasswordScreen
import top.lilink.app.feature.auth.ResetPasswordViewModel
import top.lilink.app.feature.home.HomeScreen
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.ui.navigation.Routes

@Composable
fun LiLinkApp(container: AppContainer) {
    val navController = rememberNavController()
    var startRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val expiredAt by container.signals.expiredAt.collectAsState()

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

    // Global 401: any screen can be the one that discovers the dead cookie. Clear it once, then go to
    // login carrying the current page so a successful sign-in lands back where the user was.
    LaunchedEffect(expiredAt, startRoute) {
        if (expiredAt == 0L || startRoute == null) return@LaunchedEffect
        val current = navController.currentBackStackEntry?.destination?.route
        container.session.clear()
        container.signals.acknowledge()
        if (current == null || !current.startsWith(Routes.LOGIN)) {
            Log.d("LiLink.Session", "session expired on ${current ?: "unknown"}, returning to login")
            navController.navigate(Routes.login(current)) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val route = startRoute
    if (route == null) {
        SplashScreen()
        return
    }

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
                    navController.navigate(target) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onRegister = { navController.navigate(Routes.REGISTER) },
                onForgotPassword = { navController.navigate(Routes.RESET_PASSWORD) },
            )
        }

        composable(Routes.REGISTER) {
            val viewModel: RegisterViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { RegisterViewModel(container.authApi, container.session) }
                },
            )
            RegisterScreen(
                viewModel = viewModel,
                onRegistered = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.RESET_PASSWORD) {
            val viewModel: ResetPasswordViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { ResetPasswordViewModel(container.authApi, container.session) }
                },
            )
            ResetPasswordScreen(
                viewModel = viewModel,
                onDone = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.HOME) {
            val viewModel: HomeViewModel = viewModel(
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
            HomeScreen(
                viewModel = viewModel,
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }
    }
}
