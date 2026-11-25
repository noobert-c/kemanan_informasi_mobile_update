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
                    MainApp()
                }
            }
        }
    }
}

@Composable
fun MainApp() {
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
    var isShowingAntarJemput by remember { mutableStateOf(false) }

    // Penanganan tombol Back perangkat
    BackHandler(enabled = isShowingAntarJemput || isShowingWhatsappSetting || isShowingPaketHarga || isShowingAbout || selectedOrderId != null || selectedOrderCode != null || selectedCustomerId != null || isAddingOrder || isShowingSettings || currentTab != DashboardTab.Dashboard) {
        when {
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
    } else if (isShowingAntarJemput) {
        AntarJemputScreen(
            onBack = { isShowingAntarJemput = false },
            onSettingsClick = { isShowingSettings = true },
            onBukaPesanan = { tujuan, pesanan ->
                // Navigasi ke pesanan menggunakan kode pesanan atau ID
                val orderCode = pesanan.kode
                val cleanId = orderCode.filter { it.isDigit() }.toIntOrNull()
                if (cleanId != null) {
                    selectedOrderId = cleanId
                    selectedOrderCode = null
                } else {
                    selectedOrderCode = orderCode
                    selectedOrderId = null
                }
                isShowingAntarJemput = false
            }
        )
    } else if (isShowingSettings) {
        SettingsScreen(
            onBackClick = { isShowingSettings = false },
            onWhatsAppClick = { isShowingWhatsappSetting = true },
            onPackagesAndPricesClick = { isShowingPaketHarga = true },
            onAboutClick = { isShowingAbout = true },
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
            onExit = { isAddingOrder = false },
            onSaved = {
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
}
