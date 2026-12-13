package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.sync.SyncCoordinator
import com.example.ui.components.BusyOverlayDialog
import com.example.ui.screens.KasirMainScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OwnerMainScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.KasirKuTheme
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.configureAppCheck

object KasirRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_LOGIN = "login"
    const val ROUTE_OWNER_MAIN = "owner_main"
    const val ROUTE_KASIR_MAIN = "kasir_main"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            KasirKuTheme {
                KasirKuApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onResume() {
        super.onResume()
        SyncCoordinator.onAppForeground(applicationContext)
    }

    override fun onStop() {
        super.onStop()
        SyncCoordinator.onAppBackground(applicationContext)
    }
}

@Composable
fun KasirKuApp(viewModel: KasirViewModel = viewModel()) {
    val navController = rememberNavController()

    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
    val accountPurgedNotice by viewModel.accountPurgedNotice.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val smoothEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(accountPurgedNotice) {
        if (!accountPurgedNotice.isNullOrBlank()) {
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute != KasirRoutes.ROUTE_LOGIN && currentRoute != KasirRoutes.ROUTE_SPLASH) {
                navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = KasirRoutes.ROUTE_SPLASH,
            enterTransition = {
                fadeIn(tween(260, easing = smoothEasing)) +
                    slideInHorizontally(tween(260, easing = smoothEasing)) { it / 16 } +
                    scaleIn(tween(260, easing = smoothEasing), initialScale = 0.985f)
            },
            exitTransition = {
                fadeOut(tween(200, easing = smoothEasing)) +
                    slideOutHorizontally(tween(220, easing = smoothEasing)) { -it / 24 }
            },
            popEnterTransition = {
                fadeIn(tween(260, easing = smoothEasing)) +
                    slideInHorizontally(tween(260, easing = smoothEasing)) { -it / 16 } +
                    scaleIn(tween(260, easing = smoothEasing), initialScale = 0.985f)
            },
            popExitTransition = {
                fadeOut(tween(200, easing = smoothEasing)) +
                    slideOutHorizontally(tween(220, easing = smoothEasing)) { it / 20 }
            }
        ) {
            composable(KasirRoutes.ROUTE_SPLASH) {
                SplashScreen(
                    onResolveDestination = { viewModel.resolveStartupDestination() },
                    onNavigateToLogin = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToOwnerMain = {
                        navController.navigate(KasirRoutes.ROUTE_OWNER_MAIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToKasirMain = {
                        navController.navigate(KasirRoutes.ROUTE_KASIR_MAIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_LOGIN) {
                LoginScreen(
                    viewModel = viewModel,
                    onLoginSuccess = { user ->
                        val target = if (user.isOwner) {
                            KasirRoutes.ROUTE_OWNER_MAIN
                        } else {
                            KasirRoutes.ROUTE_KASIR_MAIN
                        }
                        navController.navigate(target) {
                            popUpTo(KasirRoutes.ROUTE_LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_OWNER_MAIN) {
                OwnerMainScreen(
                    viewModel = viewModel,
                    onOpenRoleSelect = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onLogout = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_KASIR_MAIN) {
                KasirMainScreen(
                    viewModel = viewModel,
                    onOpenRoleSelect = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onLogout = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }

        BusyOverlayDialog(isBusy = isBusy, message = busyMessage)
    }
}
