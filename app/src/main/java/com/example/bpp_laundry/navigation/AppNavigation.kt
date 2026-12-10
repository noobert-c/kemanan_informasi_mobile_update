package com.example.bpp_laundry.navigation

import android.window.SplashScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.bpp_laundry.AboutScreen
import com.example.bpp_laundry.AddOrderScreen
import com.example.bpp_laundry.BusinessLocationScreen
import com.example.bpp_laundry.CustomerListScreen
import com.example.bpp_laundry.DashboardScreen
import com.example.bpp_laundry.ForgotPasswordscreen
import com.example.bpp_laundry.NewPasswordScreen
import com.example.bpp_laundry.OrderDetailScreen
import com.example.bpp_laundry.OrderListScreen
import com.example.bpp_laundry.OtpSuccessScreen
import com.example.bpp_laundry.OtpVerificationScreen

import com.example.bpp_laundry.PasswordSuccessScreen
import com.example.bpp_laundry.ReportScreen
import com.example.bpp_laundry.SettingsScreen
import com.example.bpp_laundry.SplashScreen
import com.example.bpp_laundry.WhatsAppSettingsScreen
import com.example.bpp_laundry.dashboard.DashboardTab

import com.example.bpp_laundry.onboarding.*
import com.example.bpp_laundry.ui.preview.LoginScreen
import com.example.bpp_laundry.ui.preview.RegisterScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bpp_laundry.auth.ForgotPasswordViewModel
import com.example.laundryflow.PaketHargaScreen
import kotlinx.coroutines.delay


@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val forgotPasswordViewModel: ForgotPasswordViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Screen.Login
    ) {
        composable(Screen.SplashScreen) {
            SplashScreen()
            LaunchedEffect(Unit) {
                delay(1500L)

                navController.navigate(Screen.OnBoarding1) {
                    popUpTo(Screen.SplashScreen) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
        composable(Screen.OnBoarding1) {
            OnBoarding_1(
                onSkip = {
                    navController.navigate(Screen.Login)
                },
                onNext = {
                    navController.navigate(Screen.OnBoarding2)
                }
            )
        }



        composable(Screen.OnBoarding2) {
            OnBoarding_2(
                onSkip = {
                    navController.navigate(Screen.Login)
                },
                onNext = {
                    navController.navigate(Screen.OnBoarding3)
                }
            )
        }

        composable(Screen.OnBoarding3) {
            OnBoarding_3(
                onNext = {
                    navController.navigate(Screen.Login)
                }
            )
        }

        composable(Screen.Login) {
            LoginScreen(
                onLanjutkan = {
                    navController.navigate(Screen.Home) {
                        popUpTo(Screen.Login) {
                            inclusive = true
                        }
                    }
                },
                onLupaSandi = {
                    navController.navigate(Screen.ForgotPassword)
                },
                onDaftar = {
                    navController.navigate(Screen.Register)
                }
            )
        }

        composable(Screen.Register) {
            RegisterScreen(
                onDaftar = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Register) {
                            inclusive = true
                        }
                    }
                },
                onMasuk = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Register) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        composable(Screen.ForgotPassword) {
            ForgotPasswordscreen(
                onPrevious = {
                    navController.popBackStack()
                },
                onKirimTautan = {
                    navController.navigate(Screen.OtpVerification)
                },
                onBackToLogin = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                },
                viewModel = forgotPasswordViewModel
            )
        }

        composable(Screen.OtpVerification) {
            OtpVerificationScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onVerifyClick = {
                    navController.navigate(Screen.OtpSuccess)
                },
                onBackToLoginClick = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                },
                viewModel = forgotPasswordViewModel
            )
        }

        composable(Screen.OtpSuccess) {
            OtpSuccessScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onContinueClick = {
                    navController.navigate(Screen.NewPasswordI)
                },
                onBackToLoginClick = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.NewPasswordI) {
            NewPasswordScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onSaveClick = {
                    navController.navigate(Screen.NewPasswordSuccess)
                },
                onBackToLoginClick = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                },
                viewModel = forgotPasswordViewModel
            )
        }

        composable(Screen.NewPasswordSuccess) {
            PasswordSuccessScreen(
                onContinueClick = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                },
                onBackToLoginClick = {
                    navController.navigate(Screen.Login) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                }
            )
        }

        fun navigateToTab(tab: DashboardTab) {
            val destination = when (tab) {
                DashboardTab.Dashboard -> Screen.Home
                DashboardTab.Pesanan -> Screen.Orders
                DashboardTab.Pelanggan -> Screen.Customers
                DashboardTab.Laporan -> Screen.Report
            }
            navController.navigate(destination) {
                popUpTo(Screen.Home) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        composable(Screen.Home) {
            DashboardScreen(
                onTabSelected = { tab -> navigateToTab(tab) },
                onAddOrderClick = { navController.navigate(Screen.AddOrder) },
                onOrderClick = { orderId ->
                    val cleanId = orderId.filter { it.isDigit() }
                    if (cleanId.isNotBlank()) {
                        navController.navigate("${Screen.OrderDetail}/$cleanId")
                    }
                }
            )
        }

        composable(Screen.Orders) {
            OrderListScreen(
                onTabSelected = { tab -> navigateToTab(tab) },
                onAddOrderClick = { navController.navigate(Screen.AddOrder) },
                onOrderDetailClick = { orderId ->
                    navController.navigate("${Screen.OrderDetail}/$orderId")
                }
            )
        }

        composable(Screen.Customers) {
            CustomerListScreen(
                onTabSelected = { tab -> navigateToTab(tab) },
                onAddOrderClick = { navController.navigate(Screen.AddOrder) }
            )
        }

        composable(Screen.Report) {
            ReportScreen(
                onTabSelected = { tab -> navigateToTab(tab) },
                onAddOrderClick = { navController.navigate(Screen.AddOrder) },
                onTransactionClick = { orderId ->
                    val cleanId = orderId.filter { it.isDigit() }
                    if (cleanId.isNotBlank()) {
                        navController.navigate("${Screen.OrderDetail}/$cleanId")
                    }
                }
            )
        }

        composable(Screen.AddOrder) {
            AddOrderScreen(
                onExit = { navController.popBackStack() },
                onSaved = {
                    navController.navigate(Screen.Orders) {
                        popUpTo(Screen.Home) { saveState = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable("${Screen.OrderDetail}/{orderId}") { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId")?.toIntOrNull()
            OrderDetailScreen(
                orderId = orderId,
                onBackClick = { navController.popBackStack() },
                onSettingsClick = { navController.navigate(Screen.Settings) }
            )
        }

        composable(Screen.Settings) {
            val authViewModel: com.example.bpp_laundry.auth.AuthViewModel = viewModel()
            SettingsScreen(
                onBackClick = { navController.popBackStack() },
                onLocationClick = { navController.navigate(Screen.BusinessLocation) },
                onWhatsAppClick = { navController.navigate(Screen.WhatsAppSettings) },
                onPackagesAndPricesClick = { navController.navigate(Screen.PackagesAndPrices) },
                onAboutClick = { navController.navigate(Screen.About) },
                onLogoutConfirmed = {
                    authViewModel.logout {
                        navController.navigate(Screen.Login) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(Screen.BusinessLocation) {
            BusinessLocationScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.WhatsAppSettings) {
            WhatsAppSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PackagesAndPrices) {
            PaketHargaScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.About) {
            AboutScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}