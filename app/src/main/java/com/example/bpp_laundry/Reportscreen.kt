package com.example.bpp_laundry

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Download
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bpp_laundry.data.model.OrderItemResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.repository.OrderRepository
import com.example.bpp_laundry.dashboard.DashboardTab
import com.example.bpp_laundry.ui.components.AppBottomNavigation
import com.example.bpp_laundry.ui.layout.AppMainLayout
import com.example.bpp_laundry.ui.theme.AppColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private object ReportColors {
    val Primary = Color(0xFF0F766E)
    val OnPrimary = Color.White
    val PrimaryTint = Color(0xFFCCFBF1)
    val Background = Color(0xFFF8FAFC)
    val Surface = Color.White
    val Border = Color(0xFFE2E8F0)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
    val GreenTint = Color(0xFFDCFCE7)
    val Green = Color(0xFF15803D)
}

private val Inter: FontFamily = FontFamily.Default
private val CardShape = RoundedCornerShape(16.dp)
private val ContentMaxWidth = 720.dp
private val ChartHeight = 160.dp

data class DayReportStat(
    val dayLabel: String,     // Sen, Sel, Rab, Kam, Jum, Sab, Min
    val dateKey: String,      // yyyy-MM-dd
    val dayNumber: String,    // e.g. "25"
    val orderCount: Int,
    val revenue: Long,
)

@Composable
fun ReportScreen(
    onNotificationClick: () -> Unit = {},
    onAvatarClick: () -> Unit = {},
    onTabSelected: (DashboardTab) -> Unit = {},
    onAddOrderClick: () -> Unit = {},
    onTransactionClick: (orderId: String) -> Unit = {},
    onDownloadClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingNotificationData by remember { mutableStateOf<Triple<java.io.File, String, String>?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationData
        pendingNotificationData = null
        if (granted && pending != null) {
            showPdfGeneratedNotification(context, pending.first, pending.second, pending.third)
        }
    }
    val orderRepository = remember { OrderRepository() }
    var allOrders by remember { mutableStateOf<List<OrderResponse>>(emptyList()) }
    var allOrderItems by remember { mutableStateOf<List<OrderItemResponse>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var previewReport by remember { mutableStateOf<DummyReportData?>(null) }

    // weekOffset: 0 = minggu berjalan, -1 = 1 minggu lalu, -2 = 2 minggu lalu, dst.
    var weekOffset by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        isLoading = true
        try {
            val ordersRes = orderRepository.getOrders()
            val itemsRes = orderRepository.getOrderItems()
            allOrders = ordersRes.getOrNull() ?: emptyList()
            allOrderItems = itemsRes.getOrNull() ?: emptyList()
        } catch (_: Exception) {
            // fallback gracefully
        } finally {
            isLoading = false
        }
    }

    // Hitung tanggal awal (Senin) dan akhir (Minggu) berdasarkan weekOffset
    val (startCal, endCal, dayStats, totalWeekRevenue, totalWeekOrders) = remember(
        weekOffset,
        allOrders,
        allOrderItems
    ) {
        val cal = Calendar.getInstance(Locale("id", "ID"))
        cal.firstDayOfWeek = Calendar.MONDAY
        // Tambahkan offset minggu
        cal.add(Calendar.WEEK_OF_YEAR, weekOffset)

        // Set ke hari Senin jam 00:00:00.000
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val sCal = cal.clone() as Calendar

        // Set ke hari Minggu jam 23:59:59.999
        val eCal = cal.clone() as Calendar
        eCal.add(Calendar.DAY_OF_WEEK, 6)
        eCal.set(Calendar.HOUR_OF_DAY, 23)
        eCal.set(Calendar.MINUTE, 59)
        eCal.set(Calendar.SECOND, 59)
        eCal.set(Calendar.MILLISECOND, 999)

        // Map total harga orderId -> Long
        val orderTotalMap = mutableMapOf<Int, Long>()
        for (item in allOrderItems) {
            val oId = item.orderId ?: continue
            val weight = item.weightKg ?: 0.0
            val pKg = item.pricePerKg ?: 0.0
            val clothes = item.clothesAmount ?: 0
            val pClothes = item.pricePerClothes ?: 0.0
            val itemSum = (weight * pKg).toLong() + (clothes * pClothes).toLong()
            orderTotalMap[oId] = (orderTotalMap[oId] ?: 0L) + itemSum
        }

        // Map order masuk per tanggal receivedAt (yyyy-MM-dd)
        val orderReceivedDateMap = mutableMapOf<String, MutableList<OrderResponse>>()
        // Map order lunas per tanggal pembayaran (completedAt jika ada, atau receivedAt jika paid)
        val paidOrderDateMap = mutableMapOf<String, MutableList<OrderResponse>>()

        for (ord in allOrders) {
            // Tanggal masuk (receivedAt) untuk jumlah pesanan
            val recDate = ord.receivedAt ?: ""
            val recDateStr = if (recDate.length >= 10) recDate.substring(0, 10) else ""
            if (recDateStr.isNotEmpty()) {
                orderReceivedDateMap.getOrPut(recDateStr) { mutableListOf() }.add(ord)
            }

            // Pendapatan hanya untuk pesanan yang lunas (paymentStatus == "paid")
            val isPaid = ord.paymentStatus?.equals("paid", ignoreCase = true) == true
            if (isPaid) {
                // Gunakan tanggal pembayaran: jika completedAt terisi (waktu lunas/selesai), pakai completedAt.
                // Jika completedAt null/kosong tapi paid, fallback ke receivedAt.
                val payDate = if (!ord.completedAt.isNullOrBlank() && ord.completedAt.length >= 10) {
                    ord.completedAt.substring(0, 10)
                } else if (recDateStr.isNotEmpty()) {
                    recDateStr
                } else {
                    ""
                }
                if (payDate.isNotEmpty()) {
                    paidOrderDateMap.getOrPut(payDate) { mutableListOf() }.add(ord)
                }
            }
        }

        // Generate 7 hari dari Senin s/d Minggu
        val dayParser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dayLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val stats = mutableListOf<DayReportStat>()
        val dayWalker = sCal.clone() as Calendar

        var weekRevenueAcc = 0L
        var weekOrdersAcc = 0

        for (i in 0 until 7) {
            val dateKey = dayParser.format(dayWalker.time)
            val dayNum = dayWalker.get(Calendar.DAY_OF_MONTH).toString()

            // Jumlah pesanan yang masuk pada hari ini
            val ordersReceivedThisDay = orderReceivedDateMap[dateKey] ?: emptyList()
            // Pesanan yang dibayar lunas pada hari ini
            val paidOrdersThisDay = paidOrderDateMap[dateKey] ?: emptyList()

            var revThisDay = 0L
            for (ord in paidOrdersThisDay) {
                val total = orderTotalMap[ord.id] ?: 0L
                revThisDay += total
            }

            stats.add(
                DayReportStat(
                    dayLabel = dayLabels[i],
                    dateKey = dateKey,
                    dayNumber = dayNum,
                    orderCount = ordersReceivedThisDay.size,
                    revenue = revThisDay
                )
            )

            weekRevenueAcc += revThisDay
            weekOrdersAcc += ordersReceivedThisDay.size

            dayWalker.add(Calendar.DAY_OF_MONTH, 1)
        }

        Tuple5(sCal, eCal, stats, weekRevenueAcc, weekOrdersAcc)
    }

    // Format label periode: e.g. "18 Nov – 24 Nov 2026" atau "Minggu Ini (18 - 24 Nov 2026)"
    val periodLabel = remember(startCal, endCal, weekOffset) {
        val dateFormat = SimpleDateFormat("d MMM", Locale("id", "ID"))
        val yearFormat = SimpleDateFormat("yyyy", Locale("id", "ID"))
        val startStr = dateFormat.format(startCal.time)
        val endStr = dateFormat.format(endCal.time)
        val yearStr = yearFormat.format(endCal.time)

        val baseRange = "$startStr – $endStr $yearStr"
        when (weekOffset) {
            0 -> "Minggu Ini ($baseRange)"
            -1 -> "Minggu Lalu ($baseRange)"
            else -> baseRange
        }
    }

    val currencyFormatter = remember {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    }
    val formattedTotalRevenue = "Rp " + currencyFormatter.format(totalWeekRevenue)

    AppMainLayout(
        modifier = Modifier.background(ReportColors.Background),
        topBar = {
            Header(
                onNotificationClick = onNotificationClick,
            )
        },
        content = {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ReportColors.Primary)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = ContentMaxWidth),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header Navigasi Periode Mingguan (Bisa swipe / klik panah - hanya Minggu Ini & Minggu Lalu)
                    WeeklyNavigationCard(
                        periodLabel = periodLabel,
                        canGoPrev = weekOffset > -1,
                        canGoNext = weekOffset < 0,
                        onPrevWeek = {
                            if (weekOffset > -1) weekOffset -= 1
                        },
                        onNextWeek = {
                            if (weekOffset < 0) weekOffset += 1
                        }
                    )

                    // Kartu Statistik: Total Pendapatan & Jumlah Pesanan Periode Ini
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatCard(
                            label = "Total Pendapatan",
                            value = formattedTotalRevenue,
                            icon = Icons.Outlined.AccountBalanceWallet,
                            iconBackground = ReportColors.GreenTint,
                            iconTint = ReportColors.Green,
                            modifier = Modifier.weight(1f),
                        )

                        StatCard(
                            label = "Jumlah Pesanan",
                            value = "$totalWeekOrders",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            iconBackground = ReportColors.PrimaryTint,
                            iconTint = ReportColors.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Tombol Unduh Laporan
                    DownloadButton(
                        onClick = {
                            showDateRangeDialog = true
                            onDownloadClick()
                        }
                    )

                    // Bar Chart 1: Jumlah Pesanan per Hari (Sen - Min, Swipeable)
                    SwipeableCardContainer(
                        onSwipeLeft = {
                            // Geser ke minggu ini jika sedang di minggu lalu
                            if (weekOffset < 0) weekOffset += 1
                        },
                        onSwipeRight = {
                            // Geser ke minggu lalu jika sedang di minggu ini
                            if (weekOffset > -1) weekOffset -= 1
                        }
                    ) {
                        OrderCountBarChart(
                            title = "Jumlah Pesanan per Hari",
                            subtitle = "Urutan Senin – Minggu (geser untuk minggu lain)",
                            dayStats = dayStats,
                        )
                    }

                    // Bar Chart 2: Pendapatan per Hari (Sen - Min, Swipeable)
                    SwipeableCardContainer(
                        onSwipeLeft = {
                            if (weekOffset < 0) weekOffset += 1
                        },
                        onSwipeRight = {
                            if (weekOffset > -1) weekOffset -= 1
                        }
                    ) {
                        RevenueBarChart(
                            title = "Pendapatan per Hari",
                            subtitle = "Urutan Senin – Minggu (dalam ribu rupiah)",
                            dayStats = dayStats,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        },
        bottomBar = {
            AppBottomNavigation(
                selectedTab = DashboardTab.Laporan,
                onTabSelected = onTabSelected,
                onAddClick = onAddOrderClick,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        horizontalPadding = 20.dp,
        verticalPadding = 12.dp,
        contentGap = 12.dp,
        bottomBarHeight = 104.dp,
        bottomBarPadding = 0.dp,
    )

    if (showDateRangeDialog) {
        ReportDateRangeDialog(
            onDismiss = { showDateRangeDialog = false },
            onConfirm = { startMillis, endMillis ->
                showDateRangeDialog = false
                previewReport = generateRealReport(startMillis, endMillis, allOrders, allOrderItems)
            }
        )
    }

    previewReport?.let { report ->
        ReportPreviewDialog(
            report = report,
            onDismiss = { previewReport = null },
            onSavePdf = {
                val res = saveReportAsPdf(context, report)
                res.onSuccess { (fileName, pdfFile) ->
                    previewReport = null
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingNotificationData = Triple(pdfFile, fileName, report.dateRangeLabel)
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        showPdfGeneratedNotification(context, pdfFile, fileName, report.dateRangeLabel)
                    }
                    Toast.makeText(context, "Laporan PDF telah dibuat: $fileName", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Gagal menyimpan PDF: ${err.message}", Toast.LENGTH_LONG).show()
                }
            },
            onShareWhatsApp = {
                val res = saveReportAsPdf(context, report)
                res.onSuccess { (_, pdfFile) ->
                    previewReport = null
                    shareReportPdfViaWhatsAppIntent(context, pdfFile, report.dateRangeLabel)
                }.onFailure { err ->
                    Toast.makeText(context, "Gagal membuat PDF: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Helper Tuple                                                              */
/* -------------------------------------------------------------------------- */
private data class Tuple5<A, B, C, D, E>(
    val a: A, val b: B, val c: C, val d: D, val e: E
)

/* -------------------------------------------------------------------------- */
/*  Swipeable Card Container                                                  */
/* -------------------------------------------------------------------------- */
@Composable
private fun SwipeableCardContainer(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var totalDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        val threshold = 60f
                        if (totalDrag < -threshold) {
                            onSwipeLeft()
                        } else if (totalDrag > threshold) {
                            onSwipeRight()
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = {
                        totalDrag = 0f
                    }
                )
            }
    ) {
        content()
    }
}

/* -------------------------------------------------------------------------- */
/*  Header                                                                    */
/* -------------------------------------------------------------------------- */
@Composable
private fun Header(
    onNotificationClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Laporan",
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                color = ReportColors.Text,
            ),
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
}

/* -------------------------------------------------------------------------- */
/*  Weekly Navigation Card                                                    */
/* -------------------------------------------------------------------------- */
@Composable
private fun WeeklyNavigationCard(
    periodLabel: String,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(ReportColors.Surface)
            .border(1.dp, ReportColors.Border, CardShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onPrevWeek,
            enabled = canGoPrev,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronLeft,
                contentDescription = "Minggu Sebelumnya",
                tint = if (canGoPrev) ReportColors.Primary else ReportColors.Border
            )
        }

        Text(
            text = periodLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = ReportColors.Text,
            ),
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onNextWeek,
            enabled = canGoNext,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Minggu Berikutnya",
                tint = if (canGoNext) ReportColors.Primary else ReportColors.Border
            )
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  StatCard                                                                  */
/* -------------------------------------------------------------------------- */
@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(ReportColors.Surface)
            .border(1.dp, ReportColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(iconBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = ReportColors.Muted,
            ),
        )
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = ReportColors.Text,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Tombol Unduh Laporan                                                      */
/* -------------------------------------------------------------------------- */
@Composable
private fun DownloadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fieldShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(fieldShape)
            .background(ReportColors.Surface)
            .border(1.dp, ReportColors.Primary, fieldShape)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Download,
            contentDescription = null,
            tint = ReportColors.Primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Unduh Laporan",
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = ReportColors.Primary,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Bar Chart 1: Jumlah Pesanan per Hari (Senin - Minggu)                     */
/* -------------------------------------------------------------------------- */
@Composable
private fun OrderCountBarChart(
    title: String,
    subtitle: String,
    dayStats: List<DayReportStat>,
    modifier: Modifier = Modifier,
) {
    val maxCount = (dayStats.maxOfOrNull { it.orderCount } ?: 0).coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(ReportColors.Surface)
            .border(1.dp, ReportColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = ReportColors.Text,
                ),
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = ReportColors.Muted,
                ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            dayStats.forEach { stat ->
                val fraction = if (stat.orderCount > 0) {
                    (stat.orderCount.toFloat() / maxCount).coerceIn(0.1f, 1f)
                } else {
                    0.04f
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (stat.orderCount > 0) stat.orderCount.toString() else "0",
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (stat.orderCount > 0) ReportColors.Primary else ReportColors.Muted,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(fraction)
                                .widthIn(max = 36.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (stat.orderCount > 0) ReportColors.Primary else ReportColors.Border
                                ),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stat.dayLabel,
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = ReportColors.Text,
                        ),
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Bar Chart 2: Pendapatan per Hari (Senin - Minggu)                         */
/* -------------------------------------------------------------------------- */
@Composable
private fun RevenueBarChart(
    title: String,
    subtitle: String,
    dayStats: List<DayReportStat>,
    modifier: Modifier = Modifier,
) {
    // Nilai dalam ribu rupiah
    val dayRevenuesInK = dayStats.map { (it.revenue / 1000).toInt() }
    val maxRev = (dayRevenuesInK.maxOfOrNull { it } ?: 0).coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(ReportColors.Surface)
            .border(1.dp, ReportColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = ReportColors.Text,
                ),
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = ReportColors.Muted,
                ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            dayStats.forEachIndexed { idx, stat ->
                val revK = dayRevenuesInK[idx]
                val fraction = if (revK > 0) {
                    (revK.toFloat() / maxRev).coerceIn(0.1f, 1f)
                } else {
                    0.04f
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (revK > 0) revK.toString() else "0",
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (revK > 0) ReportColors.Green else ReportColors.Muted,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(fraction)
                                .widthIn(max = 36.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (revK > 0) Color(0xFF10B981) else ReportColors.Border
                                ),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stat.dayLabel,
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = ReportColors.Text,
                        ),
                    )
                }
            }
        }
    }
}
