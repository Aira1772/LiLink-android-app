package top.lilink.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import top.lilink.app.AppContainer
import top.lilink.app.feature.auth.LoginScreen
import top.lilink.app.feature.auth.LoginViewModel
import top.lilink.app.feature.auth.RegisterScreen
import top.lilink.app.feature.auth.RegisterViewModel
import top.lilink.app.feature.auth.ResetPasswordScreen
import top.lilink.app.feature.auth.ResetPasswordViewModel
import top.lilink.app.feature.home.HomePlaceholderScreen
import top.lilink.app.ui.navigation.Routes

@Composable
fun LiLinkApp(container: AppContainer) {
    val navController = rememberNavController()
    var startRoute by rememberSaveable { mutableStateOf<String?>(null) }

    // Cold start: a live cookie is re-validated before the first frame behind it, so an expired
    // session never flashes the home skeleton.
    LaunchedEffect(Unit) {
        if (startRoute == null) {
            val user = container.session.restore()
            startRoute = if (user != null) Routes.HOME else Routes.LOGIN
        }
    }

    val route = startRoute
    if (route == null) {
        SplashScreen()
        return
    }

    NavHost(navController = navController, startDestination = route) {
        composable(Routes.LOGIN) {
            val viewModel: LoginViewModel = viewModel(
                factory = viewModelFactory { initializer { LoginViewModel(container.session) } },
            )
            LoginScreen(
                viewModel = viewModel,
                onLoggedIn = {
                    navController.navigate(Routes.HOME) {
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
            HomePlaceholderScreen(
                session = container.session,
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }
    }
}
