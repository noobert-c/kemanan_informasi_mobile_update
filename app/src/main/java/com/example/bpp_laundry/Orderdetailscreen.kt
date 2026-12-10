package com.example.bpp_laundry

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bpp_laundry.dashboard.OrderStatus
import com.example.bpp_laundry.data.model.OrderCheckpointResponse
import com.example.bpp_laundry.data.model.OrderItemResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.model.UpdateOrderRequest
import com.example.bpp_laundry.data.repository.OrderRepository
import com.example.bpp_laundry.ui.layout.AppMainLayout
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* -------------------------------------------------------------------------- */
/*  Design Tokens                                                             */
/* -------------------------------------------------------------------------- */

private object DetailColors {
    val Primary = Color(0xFF0F766E)
    val OnPrimary = Color.White
    val PrimaryTint = Color(0xFFCCFBF1)
    val Background = Color(0xFFF8FAFC)
    val Surface = Color.White
    val Border = Color(0xFFE2E8F0)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
}

private val Inter: FontFamily = FontFamily.Default
private val CardShape = RoundedCornerShape(16.dp)
private val ButtonShape = RoundedCornerShape(12.dp)
private val ContentMaxWidth = 560.dp

/* -------------------------------------------------------------------------- */
/*  Model UI                                                                  */
/* -------------------------------------------------------------------------- */

data class CheckpointStep(
    val id: Int,
    val name: String,
    val orderStatus: OrderStatus,
)

enum class PaymentStatus(val label: String, val background: Color, val content: Color) {
    Lunas("Lunas", Color(0xFFDCFCE7), Color(0xFF15803D)),
    BelumLunas("Belum Lunas", Color(0xFFFEF3C7), Color(0xFFB45309)),
}

data class SummaryRow(val label: String, val value: String)

/* -------------------------------------------------------------------------- */
/*  Screen Utama                                                              */
/* -------------------------------------------------------------------------- */

@Composable
fun OrderDetailScreen(
    orderId: Int? = null,
    orderCode: String? = null,
    onBackClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onNavigateToQrPayment: (amount: Long, packageType: String, weight: String, clothes: String, customerName: String) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { OrderRepository() }
    val rupiahFormatter = remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")) }

    var isLoading by remember { mutableStateOf(true) }
    var orderData by remember { mutableStateOf<OrderResponse?>(null) }
    var orderItems by remember { mutableStateOf<List<OrderItemResponse>>(emptyList()) }
    var checkpointsList by remember { mutableStateOf<List<OrderCheckpointResponse>>(emptyList()) }
    var currentCheckpointId by remember { mutableStateOf(2) }
    var currentPaymentStatus by remember { mutableStateOf(PaymentStatus.BelumLunas) }

    // Dialog & UI states
    var showChangeStatusDialog by remember { mutableStateOf(false) }
    var showPaymentMethodDialog by remember { mutableStateOf(false) }
    var showCashConfirmationDialog by remember { mutableStateOf(false) }
    var isUpdatingStatus by remember { mutableStateOf(false) }
    var localQrPaymentData by remember { mutableStateOf<PaymentQrUiState?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    // Memuat data dari database
    LaunchedEffect(orderId, orderCode) {
        isLoading = true
        try {
            val orderRes = if (orderId != null) {
                repository.getOrderById(orderId)
            } else {
                val allOrdersRes = repository.getOrders()
                val list = allOrdersRes.getOrNull() ?: emptyList()
                val found = if (!orderCode.isNullOrBlank()) {
                    list.firstOrNull { it.orderCode == orderCode }
                } else {
                    list.firstOrNull()
                }
                if (found != null) Result.success(found) else Result.failure(Exception("Pesanan tidak ditemukan"))
            }

            val resolvedOrder = orderRes.getOrNull()
            orderData = resolvedOrder

            if (resolvedOrder != null) {
                val targetId = resolvedOrder.id
                val itemsRes = repository.getOrderItems(orderId = targetId)
                val cpRes = repository.getOrderCheckpoints(orderId = targetId)

                orderItems = itemsRes.getOrNull() ?: emptyList()
                val cps = cpRes.getOrNull() ?: emptyList()
                checkpointsList = cps

                // Checkpoint aktif terbaru
                val latestCp = cps.firstOrNull()
                currentCheckpointId = latestCp?.checkpointId ?: 2

                // Status pembayaran
                currentPaymentStatus = if (resolvedOrder.paymentStatus?.equals("paid", ignoreCase = true) == true) {
                    PaymentStatus.Lunas
                } else {
                    PaymentStatus.BelumLunas
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("OrderDetailScreen", "Error loading order: ${e.message}", e)
        } finally {
            isLoading = false
        }
    }

    // Urutan proses pengerjaan sesuai permintaan:
    // Diterima -> Diproses -> Siap Diambil -> Diantar (jika need delivery) -> Selesai
    val allPossibleSteps = remember {
        listOf(
            CheckpointStep(2, "Diterima", OrderStatus.Diterima),
            CheckpointStep(3, "Diproses", OrderStatus.Diproses),
            CheckpointStep(4, "Siap Diambil", OrderStatus.Diambil),
            CheckpointStep(6, "Diantar", OrderStatus.Diantar),
            CheckpointStep(5, "Selesai", OrderStatus.Selesai),
        )
    }

    val isNeedDelivery = orderData?.isDeliveryNeeded ?: false
    val displaySteps = remember(isNeedDelivery) {
        if (isNeedDelivery) {
            allPossibleSteps
        } else {
            allPossibleSteps.filter { it.id != 6 }
        }
    }

    // Hitung total harga
    val totalPrice = remember(orderItems) {
        orderItems.sumOf { item ->
            val w = item.weightKg ?: 0.0
            val pkgPrice = item.pricePerKg ?: 0.0
            val c = item.clothesAmount ?: 0
            val clothesPrice = item.pricePerClothes ?: 0.0
            (w * pkgPrice) + (c * clothesPrice)
        }
    }

    // Rincian pembayaran
    val summaryRows = remember(orderItems, isNeedDelivery, totalPrice) {
        val rows = mutableListOf<SummaryRow>()
        orderItems.forEach { item ->
            val pkgName = item.packageName ?: "Paket Laundry"
            val w = item.weightKg ?: 0.0
            val pkgPrice = item.pricePerKg ?: 0.0
            if (w > 0) {
                val weightStr = if (w % 1.0 == 0.0) String.format(Locale.getDefault(), "%.0f", w) else String.format(Locale.getDefault(), "%.1f", w)
                val subtotal = (w * pkgPrice).toLong()
                rows.add(SummaryRow("$pkgName ($weightStr kg × Rp ${rupiahFormatter.format(pkgPrice.toLong())})", "Rp ${rupiahFormatter.format(subtotal)}"))
            } else if (pkgPrice > 0) {
                rows.add(SummaryRow(pkgName, "Rp ${rupiahFormatter.format(pkgPrice.toLong())}"))
            }

            val c = item.clothesAmount ?: 0
            val clothesPrice = item.pricePerClothes ?: 0.0
            if (c > 0) {
                val subtotal = (c * clothesPrice).toLong()
                rows.add(SummaryRow("Pakaian Putih ($c helai × Rp ${rupiahFormatter.format(clothesPrice.toLong())})", "Rp ${rupiahFormatter.format(subtotal)}"))
            }
        }
        if (isNeedDelivery) {
            rows.add(SummaryRow("Biaya antar jemput", "Gratis"))
        }
        if (rows.isEmpty()) {
            rows.add(SummaryRow("Layanan Laundry", "Rp ${rupiahFormatter.format(totalPrice.toLong())}"))
        }
        rows
    }

    // Keterangan layanan ringkas
    val serviceSummary = remember(orderItems) {
        val parts = mutableListOf<String>()
        val firstItem = orderItems.firstOrNull()
        if (firstItem != null) {
            if (!firstItem.packageName.isNullOrBlank()) {
                parts.add(firstItem.packageName)
            }
            val w = firstItem.weightKg
            if (w != null && w > 0) {
                val weightStr = if (w % 1.0 == 0.0) String.format(Locale.getDefault(), "%.0f", w) else String.format(Locale.getDefault(), "%.1f", w)
                parts.add("$weightStr kg")
            }
            val c = firstItem.clothesAmount
            if (c != null && c > 0) {
                parts.add("$c helai")
            }
        }
        if (parts.isNotEmpty()) parts.joinToString("  •  ") else "Layanan Laundry"
    }

    // Format tanggal diterima & estimasi
    val (receivedDateStr, estimateDateStr) = remember(orderData) {
        val rawReceived = orderData?.receivedAt
        if (!rawReceived.isNullOrBlank()) {
            try {
                val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                val parsed = parser.parse(rawReceived)
                if (parsed != null) {
                    val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID"))
                    val recStr = dateFmt.format(parsed)
                    val estTime = Date(parsed.time + 2L * 24 * 3600 * 1000)
                    val estStr = dateFmt.format(estTime)
                    recStr to estStr
                } else {
                    rawReceived to "-"
                }
            } catch (_: Exception) {
                rawReceived to "-"
            }
        } else {
            "-" to "-"
        }
    }

    val currentStatus = when (currentCheckpointId) {
        2 -> OrderStatus.Diterima
        3 -> OrderStatus.Diproses
        4 -> OrderStatus.Diambil
        5 -> OrderStatus.Selesai
        6 -> OrderStatus.Diantar
        else -> OrderStatus.Diterima
    }

    // Jika sedang dalam tampilan Settings
    if (showSettings) {
        SettingsScreen(
            onBackClick = { showSettings = false }
        )
        return
    }

    // Jika sedang dalam tampilan QRIS
    if (localQrPaymentData != null) {
        PaymentQrScreen(
            state = localQrPaymentData!!,
            onBackClick = { localQrPaymentData = null },
            onPaymentConfirmed = {
                scope.launch {
                    val targetOrderId = orderData?.id ?: orderId ?: 1
                    val localCompletedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                    repository.updateOrder(
                        UpdateOrderRequest(
                            id = targetOrderId,
                            paymentStatus = "paid",
                            completedAt = localCompletedAt
                        )
                    )
                    repository.addOrderCheckpoint(
                        orderId = targetOrderId,
                        checkpointId = 5,
                        userId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
                    )
                    currentCheckpointId = 5
                    currentPaymentStatus = PaymentStatus.Lunas
                    localQrPaymentData = null
                    Toast.makeText(context, "Pembayaran QRIS Berhasil & Pesanan Selesai", Toast.LENGTH_SHORT).show()
                }
            }
        )
        return
    }

    AppMainLayout(
        horizontalPadding = 20.dp,
        verticalPadding = 12.dp,
        contentGap = 16.dp,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DetailColors.Surface)
                        .border(1.dp, DetailColors.Border, CircleShape)
                        .clickable(role = Role.Button, onClick = onBackClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Kembali",
                        tint = DetailColors.Text,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "Detail Pesanan",
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = DetailColors.Text,
                    ),
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DetailColors.Surface)
                        .border(1.dp, DetailColors.Border, CircleShape)
                        .clickable(role = Role.Button, onClick = {
                            showSettings = true
                            onSettingsClick()
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Pengaturan",
                        tint = DetailColors.Text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        content = {
            if (isLoading && orderData == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = DetailColors.Primary)
                }
            } else {
                OrderInfoCard(
                    orderCode = orderData?.orderCode ?: "ORD-${orderData?.id ?: ""}",
                    status = currentStatus,
                    service = serviceSummary,
                    receivedDate = receivedDateStr,
                    estimateDate = estimateDateStr,
                    customerName = orderData?.customerName ?: "Pelanggan",
                    customerPhone = orderData?.customerPhone ?: "-",
                )

                // Rincian Pembayaran
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Rincian Pembayaran",
                        modifier = Modifier.weight(1f),
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            color = DetailColors.Text,
                        ),
                    )
                    PillBadge(
                        text = currentPaymentStatus.label,
                        background = currentPaymentStatus.background,
                        content = currentPaymentStatus.content,
                    )
                }

                PaymentSummaryCard(
                    rows = summaryRows,
                    total = "Rp ${rupiahFormatter.format(totalPrice.toLong())}",
                )

                if (currentPaymentStatus == PaymentStatus.BelumLunas) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DetailColors.PrimaryTint)
                            .clickable {
                                val amountLong = totalPrice.toLong()
                                val pkgName = orderItems.firstOrNull()?.packageName ?: "Layanan Laundry"
                                val wText = orderItems.firstOrNull()?.weightKg?.let { "${it} kg" } ?: ""
                                val cText = orderItems.firstOrNull()?.clothesAmount?.let { "${it} helai" } ?: ""
                                val custName = orderData?.customerName ?: "Pelanggan"

                                localQrPaymentData = PaymentQrUiState(
                                    amount = "Rp ${rupiahFormatter.format(amountLong)}",
                                    packageType = pkgName,
                                    weight = wText.ifBlank { null },
                                    clothesAmount = cText.ifBlank { null },
                                    customerName = custName,
                                    qrSeed = orderData?.orderCode ?: "QR-${orderData?.id ?: 1}",
                                )
                                onNavigateToQrPayment(amountLong, pkgName, wText, cText, custName)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (false) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCode2,
                                    contentDescription = null,
                                    tint = DetailColors.Primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Bayar Sekarang via QRIS",
                                    style = TextStyle(
                                        fontFamily = Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = DetailColors.Primary,
                                    ),
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = DetailColors.Primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Progres Pengerjaan (Skip checkpoint dianggap selesai)
                ProgressCard(
                    currentCheckpointId = currentCheckpointId,
                    steps = displaySteps,
                )
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ActionButton(
                    text = "Ubah Status",
                    primary = false,
                    onClick = { showChangeStatusDialog = true },
                    modifier = Modifier.weight(1f),
                )
                ActionButton(
                    text = "Simpan Pesanan",
                    primary = true,
                    onClick = {
                        Toast.makeText(context, "Pesanan tersimpan", Toast.LENGTH_SHORT).show()
                        onBackClick()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        },
        bottomBarHeight = 68.dp,
    )

    // =========================================================================
    // 1. Dialog Ubah Status (Hanya bisa ubah checkpoint lewat tombol ini)
    // =========================================================================
    if (showChangeStatusDialog) {
        AlertDialog(
            onDismissRequest = { showChangeStatusDialog = false },
            title = {
                Text(
                    text = "Ubah Status Pesanan",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = DetailColors.Text,
                    ),
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Pilih tahapan baru untuk pesanan ini:",
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 14.sp,
                            color = DetailColors.Muted,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    displaySteps.forEach { step ->
                        val isSelected = step.id == currentCheckpointId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) DetailColors.PrimaryTint else Color(0xFFF1F5F9))
                                .clickable {
                                    if (step.id == 5 && currentPaymentStatus != PaymentStatus.Lunas) {
                                        // Selesai & belum lunas -> munculkan popup metode pembayaran
                                        showChangeStatusDialog = false
                                        showPaymentMethodDialog = true
                                    } else {
                                        // Sudah Lunas atau checkpoint lain -> langsung ubah status di DB
                                        scope.launch {
                                            val targetOrderId = orderData?.id ?: orderId ?: 1
                                            repository.addOrderCheckpoint(
                                                orderId = targetOrderId,
                                                checkpointId = step.id,
                                                userId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId(),
                                            )
                                            currentCheckpointId = step.id
                                            showChangeStatusDialog = false
                                            Toast.makeText(context, "Status diubah ke ${step.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = step.name,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = if (isSelected) DetailColors.Primary else DetailColors.Text,
                                ),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = DetailColors.Primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showChangeStatusDialog = false }) {
                    Text("Batal", color = DetailColors.Muted)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = DetailColors.Surface,
        )
    }

    // =========================================================================
    // 2. Dialog Pilih Metode Pembayaran (Ketika Selesai Dipilih)
    // =========================================================================
    if (showPaymentMethodDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentMethodDialog = false },
            title = {
                Text(
                    text = "Pilih Metode Pembayaran",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = DetailColors.Text,
                    ),
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Pesanan selesai. Silakan pilih metode pembayaran:",
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 14.sp,
                            color = DetailColors.Muted,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    // Opsi 1: Tunai
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, DetailColors.Border, RoundedCornerShape(12.dp))
                            .clickable {
                                showPaymentMethodDialog = false
                                showCashConfirmationDialog = true
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(DetailColors.PrimaryTint),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                tint = DetailColors.Primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Tunai",
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = DetailColors.Text,
                                ),
                            )
                            Text(
                                text = "Bayar langsung di kasir",
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 12.sp,
                                    color = DetailColors.Muted,
                                ),
                            )
                        }
                    }

                    // Opsi 2: QRIS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, DetailColors.Border, RoundedCornerShape(12.dp))
                            .clickable {
                                showPaymentMethodDialog = false
                                val amountLong = totalPrice.toLong()
                                val pkgName = orderItems.firstOrNull()?.packageName ?: "Layanan Laundry"
                                val wText = orderItems.firstOrNull()?.weightKg?.let { "${it} kg" } ?: ""
                                val cText = orderItems.firstOrNull()?.clothesAmount?.let { "${it} helai" } ?: ""
                                val custName = orderData?.customerName ?: "Pelanggan"

                                localQrPaymentData = PaymentQrUiState(
                                    amount = "Rp ${rupiahFormatter.format(amountLong)}",
                                    packageType = pkgName,
                                    weight = wText.ifBlank { null },
                                    clothesAmount = cText.ifBlank { null },
                                    customerName = custName,
                                    qrSeed = orderData?.orderCode ?: "QR-${orderData?.id ?: 1}",
                                )
                                onNavigateToQrPayment(amountLong, pkgName, wText, cText, custName)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(DetailColors.PrimaryTint),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QrCode2,
                                contentDescription = null,
                                tint = DetailColors.Primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "QRIS (QR Code)",
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = DetailColors.Text,
                                ),
                            )
                            Text(
                                text = "Pindai kode QR untuk pembayaran",
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 12.sp,
                                    color = DetailColors.Muted,
                                ),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPaymentMethodDialog = false }) {
                    Text("Batal", color = DetailColors.Muted)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = DetailColors.Surface,
        )
    }

    // =========================================================================
    // 3. Dialog Konfirmasi Pembayaran Tunai
    // =========================================================================
    if (showCashConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showCashConfirmationDialog = false },
            title = {
                Text(
                    text = "Konfirmasi Pembayaran Tunai",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = DetailColors.Text,
                    ),
                )
            },
            text = {
                Text(
                    text = "Pastikan uang tunai sebesar Rp ${rupiahFormatter.format(totalPrice.toLong())} telah diterima dari pelanggan ${orderData?.customerName ?: ""}.",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        color = DetailColors.Text,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val targetOrderId = orderData?.id ?: orderId ?: 1
                            val localCompletedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                            repository.updateOrder(
                                UpdateOrderRequest(
                                    id = targetOrderId,
                                    paymentStatus = "paid",
                                    completedAt = localCompletedAt,
                                ),
                            )
                            repository.addOrderCheckpoint(
                                orderId = targetOrderId,
                                checkpointId = 5,
                                userId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId(),
                            )
                            currentCheckpointId = 5
                            currentPaymentStatus = PaymentStatus.Lunas
                            showCashConfirmationDialog = false
                            Toast.makeText(context, "Pesanan diselesaikan (Pembayaran Tunai)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DetailColors.Primary),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Konfirmasi & Selesaikan", color = DetailColors.OnPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCashConfirmationDialog = false }) {
                    Text("Batal", color = DetailColors.Muted)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = DetailColors.Surface,
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Kartu Info Pesanan                                                        */
/* -------------------------------------------------------------------------- */

@Composable
private fun OrderInfoCard(
    orderCode: String,
    status: OrderStatus,
    service: String,
    receivedDate: String,
    estimateDate: String,
    customerName: String,
    customerPhone: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(DetailColors.Surface)
            .border(1.dp, DetailColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = orderCode,
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = DetailColors.Text,
                ),
            )
            PillBadge(
                text = status.label,
                background = status.background,
                content = status.content,
                showDot = true,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = service,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = DetailColors.Text,
                ),
            )
            Text(
                text = "Diterima $receivedDate  •  Estimasi $estimateDate",
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = DetailColors.Muted,
                ),
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DetailColors.Border),
        )

        // Pelanggan
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(DetailColors.PrimaryTint),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initialsOf(customerName),
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = DetailColors.Primary,
                    ),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = customerName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = DetailColors.Text,
                    ),
                )
                Text(
                    text = customerPhone,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = DetailColors.Muted,
                    ),
                )
            }
        }
    }
}

private fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }

@Composable
private fun PillBadge(
    text: String,
    background: Color,
    content: Color,
    showDot: Boolean = false,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showDot) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(content),
            )
        }
        Text(
            text = text,
            maxLines = 1,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = content,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Ringkasan Pembayaran                                                      */
/* -------------------------------------------------------------------------- */

@Composable
private fun PaymentSummaryCard(rows: List<SummaryRow>, total: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(DetailColors.Surface)
            .border(1.dp, DetailColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = row.label,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = DetailColors.Muted,
                    ),
                )
                Text(
                    text = row.value,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = DetailColors.Text,
                    ),
                )
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DetailColors.Border),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Total",
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = DetailColors.Text,
                ),
            )
            Text(
                text = total,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = DetailColors.Primary,
                ),
            )
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Progres Pengerjaan                                                        */
/*  Diterima -> Diproses -> Siap Diambil -> Diantar (jika ada) -> Selesai     */
/*  Skip checkpoint dianggap telah diselesaikan                               */
/* -------------------------------------------------------------------------- */

@Composable
private fun ProgressCard(
    currentCheckpointId: Int,
    steps: List<CheckpointStep>,
    stepTimes: Map<Int, String> = emptyMap(),
) {
    val currentIndex = steps.indexOfFirst { it.id == currentCheckpointId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(DetailColors.Surface)
            .border(1.dp, DetailColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Progres Pengerjaan",
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = DetailColors.Text,
            ),
        )

        Column(
            modifier = Modifier.semantics {
                val currentName = steps.firstOrNull { it.id == currentCheckpointId }?.name ?: "Diterima"
                contentDescription = "Progres pengerjaan, tahap saat ini: $currentName"
            },
        ) {
            steps.forEachIndexed { index, step ->
                val isDone = if (currentCheckpointId == 5) {
                    true
                } else if (currentIndex >= 0) {
                    index < currentIndex
                } else {
                    false
                }
                val isCurrent = if (currentCheckpointId == 5) {
                    index == steps.lastIndex
                } else {
                    index == currentIndex
                }
                val isLast = index == steps.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Penanda + garis vertikal
                    Column(
                        modifier = Modifier
                            .width(24.dp)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StepMarker(done = isDone, current = isCurrent)
                        if (!isLast) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .width(2.dp)
                                    .background(if (isDone) DetailColors.Primary else DetailColors.Border),
                            )
                        }
                    }

                    // Label nama tahap
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (isLast) 0.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = step.name,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontWeight = if (isDone || isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.sp,
                                lineHeight = 24.sp,
                                color = if (isDone || isCurrent) DetailColors.Text else DetailColors.Muted,
                            ),
                        )
                        val time = stepTimes[step.id]
                        if (time != null && (isDone || isCurrent)) {
                            Text(
                                text = time,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = DetailColors.Muted,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepMarker(done: Boolean, current: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .then(
                when {
                    done -> Modifier.background(DetailColors.Primary)
                    current -> Modifier
                        .background(DetailColors.Surface)
                        .border(2.dp, DetailColors.Primary, CircleShape)
                    else -> Modifier
                        .background(DetailColors.Surface)
                        .border(1.5.dp, DetailColors.Border, CircleShape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            done -> Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = DetailColors.OnPrimary,
                modifier = Modifier.size(14.dp),
            )
            current -> Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(DetailColors.Primary),
            )
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(ButtonShape)
            .background(if (primary) DetailColors.Primary else DetailColors.Surface)
            .then(
                if (primary) Modifier else Modifier.border(1.5.dp, DetailColors.Primary, ButtonShape),
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (primary) DetailColors.OnPrimary else DetailColors.Primary,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Preview                                                                   */
/* -------------------------------------------------------------------------- */

@Preview(name = "Phone 393x852", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun OrderDetailPhonePreview() = OrderDetailScreen()
