package com.example.bpp_laundry

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bpp_laundry.auth.AuthViewModel
import com.example.bpp_laundry.auth.ForgotPasswordViewModel
import com.example.bpp_laundry.dashboard.DashboardTab
import com.example.bpp_laundry.onboarding.OnBoarding_1
import com.example.bpp_laundry.onboarding.OnBoarding_2
import com.example.bpp_laundry.onboarding.OnBoarding_3
import com.example.bpp_laundry.security.KeystoreTokenManager
import com.example.bpp_laundry.ui.preview.LoginScreen
import com.example.bpp_laundry.ui.preview.RegisterScreen
import com.example.laundryflow.PaketHargaScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        KeystoreTokenManager.init(applicationContext)

        enableEdgeToEdge()

        WindowInsetsControllerCompat(
            window,
            window.decorView
        ).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppEntry()
                }
            }
        }
    }
}

private enum class AppEntryRoute {
    SPLASH,
    ONBOARDING_1,
    ONBOARDING_2,
    ONBOARDING_3,
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD,
    OTP_VERIFICATION,
    OTP_SUCCESS,
    NEW_PASSWORD,
    NEW_PASSWORD_SUCCESS,
    MAIN
}

@Composable
fun MainAppEntry() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("bpp_laundry_app_prefs", android.content.Context.MODE_PRIVATE)
    }
    val authViewModel: AuthViewModel = viewModel()
    val forgotPasswordViewModel: ForgotPasswordViewModel = viewModel()
    val isAuthenticated by KeystoreTokenManager.isAuthenticated.collectAsState()

    var route by remember { mutableStateOf(AppEntryRoute.SPLASH) }

    // Jika sesi token dicabut atau ditolak server (401), otomatis kembali ke halaman LOGIN
    LaunchedEffect(isAuthenticated, route) {
        if (!isAuthenticated && route == AppEntryRoute.MAIN) {
            route = AppEntryRoute.LOGIN
        }
    }

    when (route) {
        AppEntryRoute.SPLASH -> {
            LaunchedEffect(Unit) {
                delay(1500)
                val hasSeenOnboarding = prefs.getBoolean("has_seen_onboarding", false)
                route = when {
                    !hasSeenOnboarding -> AppEntryRoute.ONBOARDING_1
                    isAuthenticated -> AppEntryRoute.MAIN
                    else -> AppEntryRoute.LOGIN
                }
            }
            SplashScreen()
        }
        AppEntryRoute.ONBOARDING_1 -> {
            OnBoarding_1(
                onSkip = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = if (isAuthenticated) AppEntryRoute.MAIN else AppEntryRoute.LOGIN
                },
                onNext = { route = AppEntryRoute.ONBOARDING_2 }
            )
        }
        AppEntryRoute.ONBOARDING_2 -> {
            OnBoarding_2(
                onSkip = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = if (isAuthenticated) AppEntryRoute.MAIN else AppEntryRoute.LOGIN
                },
                onNext = { route = AppEntryRoute.ONBOARDING_3 }
            )
        }
        AppEntryRoute.ONBOARDING_3 -> {
            OnBoarding_3(
                onNext = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = if (isAuthenticated) AppEntryRoute.MAIN else AppEntryRoute.LOGIN
                }
            )
        }
        AppEntryRoute.LOGIN -> {
            LoginScreen(
                onLanjutkan = {
                    route = AppEntryRoute.MAIN
                },
                onDaftar = {
                    route = AppEntryRoute.REGISTER
                },
                onLupaSandi = {
                    forgotPasswordViewModel.clearAll()
                    route = AppEntryRoute.FORGOT_PASSWORD
                },
                viewModel = authViewModel
            )
        }
        AppEntryRoute.REGISTER -> {
            BackHandler { route = AppEntryRoute.LOGIN }
            RegisterScreen(
                onDaftar = { route = AppEntryRoute.LOGIN },
                onMasuk = { route = AppEntryRoute.LOGIN },
                viewModel = authViewModel
            )
        }
        AppEntryRoute.FORGOT_PASSWORD -> {
            BackHandler { route = AppEntryRoute.LOGIN }
            ForgotPasswordscreen(
                onPrevious = { route = AppEntryRoute.LOGIN },
                onKirimTautan = { route = AppEntryRoute.OTP_VERIFICATION },
                onBackToLogin = { route = AppEntryRoute.LOGIN },
                viewModel = forgotPasswordViewModel
            )
        }
        AppEntryRoute.OTP_VERIFICATION -> {
            BackHandler { route = AppEntryRoute.FORGOT_PASSWORD }
            OtpVerificationScreen(
                onBackClick = { route = AppEntryRoute.FORGOT_PASSWORD },
                onVerifyClick = { route = AppEntryRoute.OTP_SUCCESS },
                onBackToLoginClick = { route = AppEntryRoute.LOGIN },
                viewModel = forgotPasswordViewModel
            )
        }
        AppEntryRoute.OTP_SUCCESS -> {
            BackHandler { route = AppEntryRoute.OTP_VERIFICATION }
            OtpSuccessScreen(
                onBackClick = { route = AppEntryRoute.OTP_VERIFICATION },
                onContinueClick = { route = AppEntryRoute.NEW_PASSWORD },
                onBackToLoginClick = { route = AppEntryRoute.LOGIN }
            )
        }
        AppEntryRoute.NEW_PASSWORD -> {
            BackHandler { route = AppEntryRoute.OTP_SUCCESS }
            NewPasswordScreen(
                onBackClick = { route = AppEntryRoute.OTP_SUCCESS },
                onSaveClick = { route = AppEntryRoute.NEW_PASSWORD_SUCCESS },
                onBackToLoginClick = { route = AppEntryRoute.LOGIN },
                viewModel = forgotPasswordViewModel
            )
        }
        AppEntryRoute.NEW_PASSWORD_SUCCESS -> {
            BackHandler { route = AppEntryRoute.LOGIN }
            PasswordSuccessScreen(
                onContinueClick = {
                    forgotPasswordViewModel.clearAll()
                    route = AppEntryRoute.LOGIN
                },
                onBackToLoginClick = {
                    forgotPasswordViewModel.clearAll()
                    route = AppEntryRoute.LOGIN
                }
            )
        }
        AppEntryRoute.MAIN -> {
            MainApp(
                onLogout = {
                    authViewModel.logout {
                        route = AppEntryRoute.LOGIN
                    }
                }
            )
        }
    }
}

@Composable
fun MainApp(onLogout: () -> Unit = {}) {
    val currentUserId = KeystoreTokenManager.getCurrentUserId()
    var currentTab by remember { mutableStateOf(DashboardTab.Dashboard) }
    var selectedOrderId by remember { mutableStateOf<Int?>(null) }
    var selectedOrderCode by remember { mutableStateOf<String?>(null) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var selectedCustomerName by remember { mutableStateOf<String?>(null) }
    var isAddingOrder by remember { mutableStateOf(false) }
    var isShowingSettings by remember { mutableStateOf(false) }
    var isShowingWhatsappSetting by remember { mutableStateOf(false) }
    var isShowingPaketHarga by remember { mutableStateOf(false) }
    var isShowingAbout by remember { mutableStateOf(false) }
    var isShowingBusinessLocation by remember { mutableStateOf(false) }
    var isShowingAntarJemput by remember { mutableStateOf(false) }
    var isScanningQr by remember { mutableStateOf(false) }
    var orderPrefill by remember { mutableStateOf<com.example.bpp_laundry.order.OrderPrefill?>(null) }

    // Penanganan tombol Back perangkat
    BackHandler(enabled = isShowingBusinessLocation || isShowingAntarJemput || isShowingWhatsappSetting || isShowingPaketHarga || isShowingAbout || selectedOrderId != null || selectedOrderCode != null || selectedCustomerId != null || isAddingOrder || isShowingSettings || currentTab != DashboardTab.Dashboard) {
        when {
            isShowingBusinessLocation -> isShowingBusinessLocation = false
            isShowingAntarJemput -> isShowingAntarJemput = false
            isShowingWhatsappSetting -> isShowingWhatsappSetting = false
            isShowingPaketHarga -> isShowingPaketHarga = false
            isShowingAbout -> isShowingAbout = false
            selectedOrderId != null || selectedOrderCode != null -> {
                selectedOrderId = null
                selectedOrderCode = null
            }
            selectedCustomerId != null -> {
                selectedCustomerId = null
                selectedCustomerName = null
            }
            isShowingSettings -> isShowingSettings = false
            isAddingOrder -> isAddingOrder = false
            currentTab != DashboardTab.Dashboard -> currentTab = DashboardTab.Dashboard
        }
    }

    if (isShowingWhatsappSetting) {
        WhatsAppSettingsScreen(
            onBack = { isShowingWhatsappSetting = false }
        )
    } else if (isShowingPaketHarga) {
        PaketHargaScreen(
            onBack = { isShowingPaketHarga = false }
        )
    } else if (isShowingAbout) {
        AboutScreen(
            onBackClick = { isShowingAbout = false }
        )
    } else if (isShowingBusinessLocation) {
        BusinessLocationScreen(
            onBackClick = { isShowingBusinessLocation = false }
        )
    } else if (isShowingAntarJemput) {
        AntarJemputScreen(
            onBack = { isShowingAntarJemput = false },
            onSettingsClick = { isShowingSettings = true },
            onBukaPesanan = { tujuan, pesanan ->
                val parts = pesanan.paket.split("•", "-", limit = 2).map { it.trim() }
                val pkgName = parts.firstOrNull().orEmpty()
                val qtyPart = parts.getOrNull(1).orEmpty()
                val isHelai = qtyPart.contains("helai", ignoreCase = true)
                val numStr = qtyPart.filter { it.isDigit() || it == '.' }
                orderPrefill = com.example.bpp_laundry.order.OrderPrefill(
                    customerName = tujuan.namaPelanggan,
                    packageName = pkgName,
                    weightKg = if (!isHelai) numStr else "",
                    clothesAmount = if (isHelai) numStr.substringBefore(".") else "",
                    isWhiteClothes = isHelai,
                    isDelivery = tujuan.jenis == JenisTugas.ANTAR
                )
                isShowingAntarJemput = false
                isAddingOrder = true
            }
        )
    } else if (isShowingSettings) {
        val adminName = KeystoreTokenManager.getCurrentUserName()
        val initials = adminName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "KI" }
        SettingsScreen(
            state = SettingsUiState(
                initials = initials,
                adminName = adminName,
                ownerLine = "$adminName • Pemilik usaha",
                businessName = "Keamanan Informasi"
            ),
            onBackClick = { isShowingSettings = false },
            onLocationClick = { isShowingBusinessLocation = true },
            onWhatsAppClick = { isShowingWhatsappSetting = true },
            onPackagesAndPricesClick = { isShowingPaketHarga = true },
            onAboutClick = { isShowingAbout = true },
            onLogoutConfirmed = {
                isShowingSettings = false
                onLogout()
            },
        )
    } else if (selectedOrderId != null || selectedOrderCode != null) {
        OrderDetailScreen(
            orderId = selectedOrderId,
            orderCode = selectedOrderCode,
            onBackClick = {
                selectedOrderId = null
                selectedOrderCode = null
            },
            onSettingsClick = { isShowingSettings = true },
        )
    } else if (selectedCustomerId != null) {
        CustomerDetailScreen(
            customerId = selectedCustomerId,
            customerName = selectedCustomerName,
            currentUserId = currentUserId,
            onBack = {
                selectedCustomerId = null
                selectedCustomerName = null
            },
            onSettingsClick = { isShowingSettings = true },
            onOrderClick = { orderDbId ->
                selectedOrderId = orderDbId
            },
            onTabSelected = { tab ->
                selectedCustomerId = null
                selectedCustomerName = null
                currentTab = tab
            },
            onAddOrderClick = { isAddingOrder = true }
        )
    } else if (isAddingOrder) {
        AddOrderScreen(
            prefill = orderPrefill,
            onExit = {
                orderPrefill = null
                isAddingOrder = false
            },
            onSaved = {
                orderPrefill = null
                isAddingOrder = false
                currentTab = DashboardTab.Pesanan
            }
        )
    } else {
        when (currentTab) {
            DashboardTab.Dashboard -> {
                DashboardScreen(
                    currentUserId = currentUserId,
                    onTabSelected = { tab -> currentTab = tab },
                    onAddOrderClick = { isAddingOrder = true },
                    onNotificationClick = { isShowingSettings = true },
                    onOrderClick = { orderCodeOrId ->
                        if (orderCodeOrId.all { it.isDigit() }) {
                            selectedOrderId = orderCodeOrId.toIntOrNull()
                            selectedOrderCode = null
                        } else {
                            selectedOrderCode = orderCodeOrId
                            selectedOrderId = null
                        }
                    }
                )
            }
            DashboardTab.Pesanan -> {
                OrderListScreen(
                    currentUserId = currentUserId,
                    onTabSelected = { tab -> currentTab = tab },
                    onAddOrderClick = { isAddingOrder = true },
                    onNotificationClick = { isShowingSettings = true },
                    onShuttleClick = { isShowingAntarJemput = true },
                    onScanQrClick = {
                        isScanningQr = true
                    },
                    onOrderDetailClick = { idStr ->
                        selectedOrderId = idStr.toIntOrNull()
                    }
                )
            }
            DashboardTab.Pelanggan -> {
                CustomerListScreen(
                    currentUserId = currentUserId,
                    onTabSelected = { tab -> currentTab = tab },
                    onAddOrderClick = { isAddingOrder = true },
                    onNotificationClick = { isShowingSettings = true },
                    onCustomerDetailClick = { customerId, customerName ->
                        selectedCustomerId = customerId
                        selectedCustomerName = customerName
                    }
                )
            }
            DashboardTab.Laporan -> {
                ReportScreen(
                    onTabSelected = { tab -> currentTab = tab },
                    onAddOrderClick = { isAddingOrder = true },
                    onNotificationClick = { isShowingSettings = true },
                    onTransactionClick = { orderId ->
                        val cleanId = orderId.filter { it.isDigit() }
                        selectedOrderId = cleanId.toIntOrNull()
                    }
                )
            }
        }
    }

    if (isScanningQr) {
        InAppQrScannerDialog(
            onDismiss = { isScanningQr = false },
            onQrScanned = { raw ->
                isScanningQr = false
                if (raw.all { it.isDigit() }) {
                    selectedOrderId = raw.toIntOrNull()
                    selectedOrderCode = null
                } else {
                    selectedOrderCode = raw
                    selectedOrderId = null
                }
            }
        )
    }
}
