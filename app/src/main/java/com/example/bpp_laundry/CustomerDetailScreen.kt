package com.example.bpp_laundry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bpp_laundry.dashboard.DashboardTab
import com.example.bpp_laundry.data.model.OrderItemResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.repository.CustomerRepository
import com.example.bpp_laundry.data.repository.OrderRepository
import com.example.bpp_laundry.ui.components.AppBottomNavigation
import com.example.bpp_laundry.ui.layout.AppMainLayout
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* -------------------------------------------------------------------------- */
/*  Design Tokens                                                             */
/* -------------------------------------------------------------------------- */

private object CustomerDetailColors {
    val Primary = Color(0xFF0F766E)
    val OnPrimary = Color.White
    val PrimaryTint = Color(0xFFCCFBF1)
    val Background = Color(0xFFF8FAFC)
    val Surface = Color.White
    val Border = Color(0xFFE2E8F0)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
    val Success = Color(0xFF15803D)
    val SuccessTint = Color(0xFFDCFCE7)
    val Warning = Color(0xFFB45309)
    val WarningTint = Color(0xFFFEF3C7)
    val Danger = Color(0xFFDC2626)
    val Scrim = Color(0x99000000)
}

private val Inter: FontFamily = FontFamily.Default
private val CardShape = RoundedCornerShape(16.dp)

/* -------------------------------------------------------------------------- */
/*  Models                                                                    */
/* -------------------------------------------------------------------------- */

data class OrderHistory(
    val orderDbId: Int,
    val title: String,
    val subtitle: String,
    val amount: String,
    val isPaid: Boolean = false,
)

data class CustomerDetailUiState(
    val screenTitle: String = "Detail Pelanggan",
    val customerName: String = "Pelanggan",
    val customerPhone: String = "-",
    val totalOrders: String = "0",
    val totalSpent: String = "Rp 0",
    val lastOrder: String = "-",
    val ordersLabel: String = "Pesanan",
    val payButtonLabel: String = "Catat Pembayaran",
    val orders: List<OrderHistory> = emptyList(),
)

/* -------------------------------------------------------------------------- */
/*  Customer Detail Screen                                                    */
/* -------------------------------------------------------------------------- */

@Composable
fun CustomerDetailScreen(
    customerId: String? = null,
    customerName: String? = null,
    currentUserId: Int = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId(),
    state: CustomerDetailUiState = CustomerDetailUiState(),
    showExitDialog: Boolean = false,
    onBack: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onPay: () -> Unit = {},
    onOrderClick: (orderDbId: Int) -> Unit = {},
    onTabSelected: (DashboardTab) -> Unit = {},
    onAddOrderClick: () -> Unit = {},
    onConfirmExit: () -> Unit = {},
    onDismissExit: () -> Unit = {},
) {
    val orderRepository = remember { OrderRepository() }
    val customerRepository = remember { CustomerRepository() }
    val rupiahFormatter = remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")) }

    var isLoading by remember { mutableStateOf(true) }
    var resolvedName by remember { mutableStateOf(customerName ?: state.customerName) }
    var resolvedPhone by remember { mutableStateOf(state.customerPhone) }
    var totalOrdersCount by remember { mutableStateOf(0) }
    var totalUnpaidAmount by remember { mutableStateOf(0L) }
    var lastReceivedDateFormatted by remember { mutableStateOf("-") }
    var orderHistoryList by remember { mutableStateOf<List<OrderHistory>>(emptyList()) }

    val cIdInt = customerId?.toIntOrNull()

    LaunchedEffect(customerId) {
        isLoading = true
        try {
            // 1. Ambil data customer (termasuk nomor HP)
            if (cIdInt != null) {
                val customersRes = customerRepository.getCustomers(userId = currentUserId)
                val foundCust = customersRes.getOrNull()?.firstOrNull { it.id == cIdInt }
                if (foundCust != null) {
                    resolvedName = foundCust.name
                    resolvedPhone = foundCust.phone ?: "-"
                }
            }

            // 2. Ambil semua pesanan dan filter berdasarkan customer_id
            val ordersRes = orderRepository.getOrders()
            val allOrders = ordersRes.getOrNull() ?: emptyList()

            val customerOrders = if (cIdInt != null) {
                allOrders.filter { it.customerId == cIdInt }
            } else if (!customerName.isNullOrBlank()) {
                allOrders.filter { it.customerName.equals(customerName, ignoreCase = true) }
            } else {
                emptyList()
            }

            // Ambil order items untuk kalkulasi nominal masing-masing pesanan
            val allItemsRes = orderRepository.getOrderItems()
            val allItems = allItemsRes.getOrNull() ?: emptyList()
            val itemsByOrderId = allItems.groupBy { it.orderId }

            // Kalkulasi
            totalOrdersCount = customerOrders.size

            var unpaidSum = 0L
            val historyItems = mutableListOf<OrderHistory>()

            // Format tanggal Indonesia
            val inputDateParser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val outputDateFormatter = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID"))
            val shortDateFormatter = SimpleDateFormat("d MMM", Locale.forLanguageTag("id-ID"))

            // Cari tanggal pesanan terakhir diterima
            var latestDate: Date? = null

            for (order in customerOrders) {
                val isPaid = order.paymentStatus?.equals("paid", ignoreCase = true) == true
                val items = itemsByOrderId[order.id] ?: emptyList()

                val orderTotal = items.sumOf { item ->
                    val w = item.weightKg ?: 0.0
                    val pkgPrice = item.pricePerKg ?: 0.0
                    val c = item.clothesAmount ?: 0
                    val clothesPrice = item.pricePerClothes ?: 0.0
                    (w * pkgPrice) + (c * clothesPrice)
                }.toLong()

                if (!isPaid) {
                    unpaidSum += orderTotal
                }

                // Parse tanggal diterima
                val parsedDate = order.receivedAt?.let {
                    try {
                        inputDateParser.parse(it)
                    } catch (_: Exception) {
                        null
                    }
                }

                if (parsedDate != null) {
                    if (latestDate == null || parsedDate.after(latestDate)) {
                        latestDate = parsedDate
                    }
                }

                val formattedDate = if (parsedDate != null) {
                    outputDateFormatter.format(parsedDate)
                } else {
                    order.receivedAt ?: "-"
                }

                // Nama layanan/paket
                val primaryPackageName = items.firstOrNull()?.packageName ?: "Layanan Laundry"
                val orderCodeDisplay = order.orderCode ?: "ORD-${order.id}"

                historyItems.add(
                    OrderHistory(
                        orderDbId = order.id,
                        title = "$orderCodeDisplay • $primaryPackageName",
                        subtitle = formattedDate,
                        amount = "Rp ${rupiahFormatter.format(orderTotal)}",
                        isPaid = isPaid,
                    )
                )
            }

            totalUnpaidAmount = unpaidSum
            lastReceivedDateFormatted = if (latestDate != null) {
                shortDateFormatter.format(latestDate)
            } else {
                "-"
            }
            orderHistoryList = historyItems
        } catch (e: Exception) {
            android.util.Log.e("CustomerDetailScreen", "Error loading customer detail: ${e.message}", e)
        } finally {
            isLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AppMainLayout(
            horizontalPadding = 20.dp,
            verticalPadding = 16.dp,
            contentGap = 16.dp,
            bottomBarHeight = 104.dp,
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
                            .background(CustomerDetailColors.Surface)
                            .border(1.dp, CustomerDetailColors.Border, CircleShape)
                            .clickable(role = Role.Button, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali",
                            tint = CustomerDetailColors.Text,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Text(
                        text = "Detail Pelanggan",
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = CustomerDetailColors.Text,
                        ),
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CustomerDetailColors.Surface)
                            .border(1.dp, CustomerDetailColors.Border, CircleShape)
                            .clickable(role = Role.Button, onClick = onSettingsClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Pengaturan",
                            tint = CustomerDetailColors.Text,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
            content = {
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = CustomerDetailColors.Primary)
                    }
                } else {
                    // Info Profil Pelanggan
                    CustomerProfileCard(
                        name = resolvedName,
                        phone = resolvedPhone,
                    )

                    // Kartu Ringkasan Statistik
                    SummarySection(
                        totalOrders = totalOrdersCount.toString(),
                        totalToPay = "Rp ${rupiahFormatter.format(totalUnpaidAmount)}",
                        lastOrder = lastReceivedDateFormatted,
                    )

                    // Daftar Riwayat Transaksi
                    HistorySection(
                        ordersLabel = state.ordersLabel,
                        orders = orderHistoryList,
                        onOrderClick = { item -> onOrderClick(item.orderDbId) },
                    )

                    // Tombol Aksi jika ada yang belum lunas
                    if (totalUnpaidAmount > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CustomerDetailColors.Primary)
                                .clickable(role = Role.Button, onClick = onPay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Bayar Tagihan (Rp ${rupiahFormatter.format(totalUnpaidAmount)})",
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = CustomerDetailColors.OnPrimary,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            },
            bottomBar = {
                AppBottomNavigation(
                    selectedTab = DashboardTab.Pelanggan,
                    onTabSelected = onTabSelected,
                    onAddClick = onAddOrderClick,
                )
            }
        )

        if (showExitDialog) {
            ExitConfirmationDialog(onConfirm = onConfirmExit, onDismiss = onDismissExit)
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Customer Profile Card                                                     */
/* -------------------------------------------------------------------------- */

@Composable
private fun CustomerProfileCard(
    name: String,
    phone: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CustomerDetailColors.Surface)
            .border(1.dp, CustomerDetailColors.Border, CardShape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(CustomerDetailColors.PrimaryTint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initialsOf(name),
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = CustomerDetailColors.Primary,
                ),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = CustomerDetailColors.Text,
                ),
            )
            Text(
                text = phone,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = CustomerDetailColors.Muted,
                ),
            )
        }
    }
}

private fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }

/* -------------------------------------------------------------------------- */
/*  Summary Section                                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun SummarySection(
    totalOrders: String,
    totalToPay: String,
    lastOrder: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CustomerDetailColors.Surface)
            .border(1.dp, CustomerDetailColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Ringkasan",
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = CustomerDetailColors.Text,
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatItem(
                value = totalOrders,
                label = "Total Pesanan",
                modifier = Modifier.weight(1f),
            )
            StatItem(
                value = totalToPay,
                label = "Total Harus Dibayar",
                modifier = Modifier.weight(1.4f),
            )
            StatItem(
                value = lastOrder,
                label = "Terakhir Diterima",
                modifier = Modifier.weight(1.1f),
            )
        }
    }
}

@Composable
private fun StatItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CustomerDetailColors.Background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = CustomerDetailColors.Primary,
            ),
        )
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                color = CustomerDetailColors.Muted,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  History Section                                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun HistorySection(
    ordersLabel: String,
    orders: List<OrderHistory>,
    onOrderClick: (OrderHistory) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CustomerDetailColors.Surface)
            .border(1.dp, CustomerDetailColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = ordersLabel,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = CustomerDetailColors.Text,
            ),
        )

        if (orders.isEmpty()) {
            Text(
                text = "Belum ada pesanan untuk pelanggan ini.",
                modifier = Modifier.padding(vertical = 12.dp),
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    color = CustomerDetailColors.Muted,
                ),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                orders.forEach { item ->
                    OrderHistoryRow(item = item, onClick = { onOrderClick(item) })
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryRow(
    item: OrderHistory,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CustomerDetailColors.Background)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(CustomerDetailColors.PrimaryTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.ReceiptLong,
                contentDescription = null,
                tint = CustomerDetailColors.Primary,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = CustomerDetailColors.Text,
                ),
            )
            Text(
                text = item.subtitle,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    color = CustomerDetailColors.Muted,
                ),
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.amount,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = CustomerDetailColors.Primary,
                ),
            )

            val badgeBg = if (item.isPaid) CustomerDetailColors.SuccessTint else CustomerDetailColors.WarningTint
            val badgeColor = if (item.isPaid) CustomerDetailColors.Success else CustomerDetailColors.Warning
            val statusText = if (item.isPaid) "Lunas" else "Belum Lunas"

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = statusText,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = badgeColor,
                    ),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(CustomerDetailColors.Surface)
                .clickable(
                    onClickLabel = "Lihat detail pesanan",
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Detail Pesanan",
                tint = CustomerDetailColors.Primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Exit Confirmation Dialog                                                  */
/* -------------------------------------------------------------------------- */

@Composable
fun ExitConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String = "Keluar dari pembayaran?",
    message: String = "Pembayaran QR belum selesai. Jika keluar sekarang, transaksi ini tidak akan diproses.",
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(CustomerDetailColors.Scrim)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CustomerDetailColors.Surface,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerDetailColors.Text,
                        ),
                    )
                    Text(
                        text = message,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 13.sp,
                            color = CustomerDetailColors.Muted,
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, CustomerDetailColors.Border, RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Batal",
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CustomerDetailColors.Text,
                            ),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CustomerDetailColors.Danger)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Ya, Keluar",
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Preview                                                                   */
/* -------------------------------------------------------------------------- */

@Preview(showSystemUi = true)
@Composable
private fun CustomerDetailPreview() {
    CustomerDetailScreen()
}
