package com.example.bpp_laundry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bpp_laundry.dashboard.DashboardTab
import com.example.bpp_laundry.dashboard.OrderStatus
import com.example.bpp_laundry.dashboard.RecentOrder
import com.example.bpp_laundry.data.repository.OrderRepository
import com.example.bpp_laundry.ui.components.AppBottomNavigation
import com.example.bpp_laundry.ui.components.AppOrderCard
import com.example.bpp_laundry.ui.components.DashboardStatCard
import com.example.bpp_laundry.ui.layout.AppMainLayout
import com.example.bpp_laundry.ui.theme.AppColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    currentUserId: Int? = null,
    onOrderClick: (String) -> Unit = {},
    onAddOrderClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onTabSelected: (DashboardTab) -> Unit = {},
) {
    val repository = remember { OrderRepository() }
    val rupiahFormatter = remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")) }

    var selectedTab by remember {
        mutableStateOf(DashboardTab.Dashboard)
    }

    var isLoading by remember { mutableStateOf(true) }
    var totalActiveOrdersCount by remember { mutableIntStateOf(0) }
    var inProcessOrdersCount by remember { mutableIntStateOf(0) }
    var readyOrdersCount by remember { mutableIntStateOf(0) }
    var todayRevenueLong by remember { mutableStateOf(0L) }
    var recentOrdersList by remember { mutableStateOf<List<RecentOrder>>(emptyList()) }

    // Memuat data dari database
    LaunchedEffect(currentUserId) {
        isLoading = true
        try {
            val ordersRes = repository.getOrders(createdBy = currentUserId)
            val itemsRes = repository.getOrderItems()
            val checkpointsRes = repository.getOrderCheckpoints()

            val ordersData = ordersRes.getOrNull() ?: emptyList()
            val itemsData = itemsRes.getOrNull() ?: emptyList()
            val checkpointsData = checkpointsRes.getOrNull() ?: emptyList()

            val itemsByOrderId = itemsData.groupBy { it.orderId }
            val checkpointsByOrderId = checkpointsData.groupBy { it.orderId }

            // Filter pesanan hari ini saja berdasarkan receivedAt
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val todayOrders = ordersData.filter { order ->
                val recAt = order.receivedAt ?: ""
                recAt.startsWith(todayStr)
            }

            // Hitung pendapatan hanya untuk pesanan yang lunas HARI INI
            // (termasuk pesanan dari hari sebelumnya yang baru dilunasi hari ini)
            var revenueSum = 0L
            for (order in ordersData) {
                val isPaid = order.paymentStatus?.equals("paid", ignoreCase = true) == true
                if (isPaid) {
                    val payDateStr = if (!order.completedAt.isNullOrBlank() && order.completedAt.length >= 10) {
                        order.completedAt.substring(0, 10)
                    } else {
                        val rec = order.receivedAt ?: ""
                        if (rec.length >= 10) rec.substring(0, 10) else ""
                    }

                    if (payDateStr == todayStr) {
                        val itemsForOrder = itemsByOrderId[order.id] ?: emptyList()
                        val totalOrderPrice = itemsForOrder.sumOf { item ->
                            val w = item.weightKg ?: 0.0
                            val pkgPrice = item.pricePerKg ?: 0.0
                            val c = item.clothesAmount ?: 0
                            val clothesPrice = item.pricePerClothes ?: 0.0
                            (w * pkgPrice) + (c * clothesPrice)
                        }.toLong()
                        revenueSum += totalOrderPrice
                    }
                }
            }

            // Hitung statistik ringkasan:
            // 1. Pesanan (Total aktif hari ini): pesanan masuk hari ini yang belum selesai (cpId != 5)
            // 2. Diproses: seluruh pesanan yang SAAT INI sedang diproses (cpId == 3),
            //    termasuk pesanan dari hari-hari sebelumnya yang masih diproses sampai hari ini.
            // 3. Selesai: pesanan yang SELESAI PADA HARI INI (cpId == 5 atau cpId == 4) dengan completedAt/tanggal selesai hari ini.
            var activeTodayCount = 0
            var inProcessCount = 0
            var completedTodayCount = 0

            for (order in ordersData) {
                val checkpointsForOrder = checkpointsByOrderId[order.id] ?: emptyList()
                val latestCp = checkpointsForOrder.firstOrNull()
                val cpId = latestCp?.checkpointId ?: 2

                val recAt = order.receivedAt ?: ""
                val isReceivedToday = recAt.startsWith(todayStr)

                // Pesanan masuk hari ini yang belum selesai
                if (isReceivedToday && cpId != 5) {
                    activeTodayCount++
                }

                // Masih diproses sampai hari ini (checkpoint 3 = Diproses)
                if (cpId == 3) {
                    inProcessCount++
                }

                // Selesai di hari ini:
                // Cek apakah checkpoint saat ini adalah Selesai (5) atau Siap Diambil (4),
                // dan tanggal completedAt adalah hari ini (atau jika completedAt kosong tapi masuk hari ini)
                if (cpId == 5 || cpId == 4) {
                    val compAt = order.completedAt ?: ""
                    val isCompletedToday = if (compAt.length >= 10) {
                        compAt.startsWith(todayStr)
                    } else {
                        // fallback jika completedAt null, cek receivedAt
                        isReceivedToday
                    }
                    if (isCompletedToday) {
                        completedTodayCount++
                    }
                }
            }

            // Mapping pesanan hari ini
            val mappedOrders = todayOrders.map { order ->
                val itemsForOrder = itemsByOrderId[order.id] ?: emptyList()
                val checkpointsForOrder = checkpointsByOrderId[order.id] ?: emptyList()

                // Hitung total harga
                val totalPriceLong = itemsForOrder.sumOf { item ->
                    val w = item.weightKg ?: 0.0
                    val pkgPrice = item.pricePerKg ?: 0.0
                    val c = item.clothesAmount ?: 0
                    val clothesPrice = item.pricePerClothes ?: 0.0
                    (w * pkgPrice) + (c * clothesPrice)
                }.toLong()

                val priceText = "Rp${rupiahFormatter.format(totalPriceLong)}"

                // Detail teks layanan
                val firstItem = itemsForOrder.firstOrNull()
                val detailText = if (firstItem != null) {
                    val pkgName = firstItem.packageName ?: "Paket Laundry"
                    val w = firstItem.weightKg
                    val c = firstItem.clothesAmount
                    if (w != null && w > 0) {
                        val weightStr = if (w % 1.0 == 0.0) String.format(Locale.getDefault(), "%.0f", w) else String.format(Locale.getDefault(), "%.1f", w)
                        "$pkgName • $weightStr kg"
                    } else if (c != null && c > 0) {
                        "$pkgName • $c helai"
                    } else {
                        pkgName
                    }
                } else {
                    "Layanan Laundry"
                }

                // Checkpoint terakhir berdasarkan checkpoint_id
                val latestCheckpoint = checkpointsForOrder.firstOrNull()
                val cpId = latestCheckpoint?.checkpointId ?: 2
                val status = when (cpId) {
                    2 -> OrderStatus.Diterima
                    3 -> OrderStatus.Diproses
                    4 -> OrderStatus.SiapDiambil
                    5 -> OrderStatus.Selesai
                    6 -> OrderStatus.Diantar
                    else -> OrderStatus.Diterima
                }

                // Gunakan orderCode untuk ID tampilan & navigasi (fallback ke order.id.toString())
                val displayId = order.orderCode ?: "ORD-${order.id}"

                RecentOrder(
                    id = displayId,
                    customer = order.customerName ?: "Pelanggan",
                    detail = detailText,
                    status = status,
                    price = priceText,
                )
            }

            totalActiveOrdersCount = activeTodayCount
            inProcessOrdersCount = inProcessCount
            readyOrdersCount = completedTodayCount
            todayRevenueLong = revenueSum

            // Pesanan terbaru hari ini (maksimal 5)
            recentOrdersList = mappedOrders.take(5)
        } catch (e: Exception) {
            android.util.Log.e("DashboardScreen", "Error loading dashboard data: ${e.message}", e)
        } finally {
            isLoading = false
        }
    }

    AppMainLayout(
        horizontalPadding = 20.dp,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "BPP Laundry",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextMain,
                )

                IconButton(
                    onClick = onNotificationClick
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Pengaturan",
                        tint = AppColors.TextMain,
                    )
                }
            }
        },
        content = {
            // Greeting
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Selamat pagi!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextMain,
                )

                Text(
                    text = "Berikut ringkasan laundry hari ini.",
                    fontSize = 14.sp,
                    color = AppColors.TextSecondary,
                )
            }

            // Ringkasan statistik
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Ringkasan",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.TextMain,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DashboardStatCard(
                        title = "Pesanan",
                        value = totalActiveOrdersCount.toString(),
                        prefixIcon = painterResource(R.drawable.ic_dashboard_order),
                        modifier = Modifier.weight(1f),
                    )

                    DashboardStatCard(
                        title = "Diproses",
                        value = inProcessOrdersCount.toString(),
                        prefixIcon = painterResource(R.drawable.ic_dashboard_process),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DashboardStatCard(
                        title = "Selesai",
                        value = readyOrdersCount.toString(),
                        prefixIcon = painterResource(R.drawable.ic_dashboard_ready),
                        modifier = Modifier.weight(1f),
                    )

                    DashboardStatCard(
                        title = "Pendapatan",
                        value = "Rp${rupiahFormatter.format(todayRevenueLong)}",
                        prefixIcon = painterResource(R.drawable.ic_dashboard_gain),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Pesanan terbaru
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pesanan Terbaru",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.TextMain,
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = AppColors.PrimaryApp,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                } else if (recentOrdersList.isEmpty()) {
                    Text(
                        text = "Belum ada pesanan terbaru.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        color = AppColors.TextSecondary,
                    )
                } else {
                    recentOrdersList.forEach { order ->
                        OrderCard(
                            order = OrderItem(
                                id = order.id,
                                customer = order.customer,
                                detail = order.detail,
                                price = order.price.replace("Rp", "Rp ").replace("Rp  ", "Rp "),
                                status = order.status,
                                checkpointId = 0,
                            ),
                            onDetailClick = { onOrderClick(order.id) },
                        )
                    }
                }
            }
        },
        bottomBar = {
            AppBottomNavigation(
                selectedTab = selectedTab,
                onTabSelected = { tab ->
                    selectedTab = tab
                    onTabSelected(tab)
                },
                onAddClick = onAddOrderClick,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun RecentOrderCard(
    order: RecentOrder,
    onDetailClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White)
            .border(1.dp, Color(0xFFE2E8F0), cardShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onDetailClick(order.id) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = order.id,
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                ),
            )
            Text(
                text = order.customer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = Color(0xFF0F172A),
                ),
            )
            Text(
                text = order.detail,
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                ),
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            com.example.bpp_laundry.ui.components.AppStatusBadge(
                text = order.status.label,
                backgroundColor = order.status.background,
                textColor = order.status.content,
            )
            Text(
                text = order.price,
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF0F766E),
                ),
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xFFF5F7F8)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Lihat detail",
                tint = Color(0xFF64748B),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DashboardStat(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Card(
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                color = AppColors.TextSecondary,
            )

            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextMain,
            )
        }
    }
}
