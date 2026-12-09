package com.example.bpp_laundry

import androidx.compose.runtime.LaunchedEffect
import com.example.bpp_laundry.ui.preview.LoginScreen
import com.example.bpp_laundry.ui.preview.RegisterScreen
import com.example.bpp_laundry.onboarding.OnBoarding_1
import com.example.bpp_laundry.onboarding.OnBoarding_2
import com.example.bpp_laundry.onboarding.OnBoarding_3
import kotlinx.coroutines.delay
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.bpp_laundry.dashboard.DashboardTab
import com.example.bpp_laundry.WhatsAppSettingsScreen
import com.example.laundryflow.PaketHargaScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
    MAIN
}

@Composable
fun MainAppEntry() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("bpp_laundry_app_prefs", android.content.Context.MODE_PRIVATE)
    }
    var route by remember { mutableStateOf(AppEntryRoute.SPLASH) }

    when (route) {
        AppEntryRoute.SPLASH -> {
            LaunchedEffect(Unit) {
                delay(1800)
                val hasSeenOnboarding = prefs.getBoolean("has_seen_onboarding", false)
                route = if (!hasSeenOnboarding) AppEntryRoute.ONBOARDING_1 else AppEntryRoute.MAIN
            }
            SplashScreen()
        }
        AppEntryRoute.ONBOARDING_1 -> {
            OnBoarding_1(
                onSkip = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = AppEntryRoute.MAIN
                },
                onNext = { route = AppEntryRoute.ONBOARDING_2 }
            )
        }
        AppEntryRoute.ONBOARDING_2 -> {
            OnBoarding_2(
                onSkip = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = AppEntryRoute.MAIN
                },
                onNext = { route = AppEntryRoute.ONBOARDING_3 }
            )
        }
        AppEntryRoute.ONBOARDING_3 -> {
            OnBoarding_3(
                onNext = {
                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                    route = AppEntryRoute.MAIN
                }
            )
        }
        AppEntryRoute.LOGIN,
        AppEntryRoute.REGISTER,
        AppEntryRoute.FORGOT_PASSWORD,
        AppEntryRoute.MAIN -> {
            MainApp(
                onLogout = {
                    route = AppEntryRoute.MAIN
                }
            )
        }
    }
}

@Composable
fun MainApp(onLogout: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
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
        SettingsScreen(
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
