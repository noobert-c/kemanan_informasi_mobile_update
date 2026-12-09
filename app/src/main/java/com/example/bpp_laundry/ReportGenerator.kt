package com.example.bpp_laundry

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.bpp_laundry.data.model.OrderItemResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.remote.RetrofitClient
import com.example.bpp_laundry.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

data class DailyOrderMetric(
    val dateLabel: String,
    val regularCount: Int,
    val antarCount: Int,
    val jemputCount: Int,
    val income: Long
) {
    val totalCount: Int get() = regularCount + antarCount + jemputCount
}

data class DailyPackageMetric(
    val dateLabel: String,
    val quantity: Float // kg atau helai
)

data class PackageChartData(
    val packageName: String,
    val unit: String, // "kg" atau "helai"
    val colorHex: Int,
    val dailyMetrics: List<DailyPackageMetric>,
    val totalRevenue: Long
) {
    val totalQuantity: Float get() = dailyMetrics.sumOf { it.quantity.toDouble() }.toFloat()
}

data class DummyReportData(
    val startDateMillis: Long,
    val endDateMillis: Long,
    val dateRangeLabel: String,
    val generatedAtLabel: String,
    val dailyOrders: List<DailyOrderMetric>,
    val packageCharts: List<PackageChartData>,
    val totalPaidRevenue: Long,
    val totalUnpaidAmount: Long,
    val fullDailyRows: List<DailyOrderMetric> = emptyList()
) {
    val totalOrders: Int get() = dailyOrders.sumOf { it.totalCount }
    val totalRegular: Int get() = dailyOrders.sumOf { it.regularCount }
    val totalAntar: Int get() = dailyOrders.sumOf { it.antarCount }
    val totalJemput: Int get() = dailyOrders.sumOf { it.jemputCount }
    val averageDailyIncome: Long get() = if (dailyOrders.isNotEmpty()) totalPaidRevenue / dailyOrders.size else 0L
}

private fun formatRupiahReport(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    return "Rp ${formatter.format(amount)}"
}

private fun formatShortRupiah(amount: Long): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.forLanguageTag("id-ID"), "%.1fjt", amount / 1_000_000f)
        amount >= 1_000 -> "${amount / 1_000}rb"
        else -> amount.toString()
    }
}

private fun formatQty(qty: Float, unit: String): String {
    val clean = if (qty % 1f == 0f) qty.toInt().toString() else String.format(Locale.forLanguageTag("id-ID"), "%.1f", qty)
    return "$clean $unit"
}

private fun parseOrderDateMillis(dateStr: String?): Long? {
    if (dateStr.isNullOrBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd"
    )
    for (p in patterns) {
        try {
            val sdf = SimpleDateFormat(p, Locale.getDefault())
            val d = sdf.parse(dateStr.trim())
            if (d != null) return d.time
        } catch (_: Exception) {
        }
    }
    return null
}

private fun startOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun endOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return cal.timeInMillis
}

fun generateRealReport(
    startDateMillis: Long,
    endDateMillis: Long,
    orders: List<OrderResponse>,
    orderItems: List<OrderItemResponse>
): DummyReportData {
    val idLocale = Locale.forLanguageTag("id-ID")
    val dateFmt = SimpleDateFormat("dd MMM yyyy", idLocale)
    val shortFmt = SimpleDateFormat("dd/MM", idLocale)
    val timeFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)

    val rangeStart = startOfDayMillis(minOf(startDateMillis, endDateMillis))
    val rangeEnd = endOfDayMillis(maxOf(startDateMillis, endDateMillis))

    val startLabel = dateFmt.format(Date(rangeStart))
    val endLabel = dateFmt.format(Date(rangeEnd))

    val itemsByOrderId = orderItems.groupBy { it.orderId }
    fun orderTotalPrice(orderId: Int): Long {
        val items = itemsByOrderId[orderId].orEmpty()
        return items.sumOf { item ->
            val kgCost = (item.weightKg ?: 0.0) * (item.pricePerKg ?: 0.0)
            val pcsCost = (item.clothesAmount ?: 0) * (item.pricePerClothes ?: 0.0)
            (kgCost + pcsCost).toLong()
        }
    }

    // Build daily buckets (maksimal 10 titik hari agar chart di PDF tetap lega & terbaca)
    val dayMillis = 24L * 60L * 60L * 1000L
    val totalDays = (((rangeEnd - rangeStart) / dayMillis).toInt() + 1).coerceAtLeast(1)
    val bucketCount = totalDays.coerceIn(1, 10)
    val bucketStarts = (0 until bucketCount).map { i ->
        rangeStart + (i * (rangeEnd - rangeStart + 1) / bucketCount)
    }

    fun bucketIndexFor(ts: Long): Int {
        if (ts < rangeStart || ts > rangeEnd) return -1
        for (i in bucketStarts.indices.reversed()) {
            if (ts >= bucketStarts[i]) return i
        }
        return 0
    }

    val regCounts = IntArray(bucketCount)
    val antarCounts = IntArray(bucketCount)
    val jemputCounts = IntArray(bucketCount)
    val dayIncomes = LongArray(bucketCount)

    var totalPaidRevenue = 0L
    var totalUnpaidAmount = 0L

    // Rekap harian lengkap (1 baris per hari, tanpa ada hari yang di-skip)
    val fullDayReg = IntArray(totalDays)
    val fullDayAntar = IntArray(totalDays)
    val fullDayJemput = IntArray(totalDays)
    val fullDayIncome = LongArray(totalDays)

    fun exactDayIndexFor(ts: Long): Int {
        if (ts < rangeStart || ts > rangeEnd) return -1
        return ((ts - rangeStart) / dayMillis).toInt().coerceIn(0, totalDays - 1)
    }

    // Package aggregation: key = "$pkgName||$unit"
    data class PkgAcc(
        val name: String,
        val unit: String,
        val dailyQty: FloatArray,
        var revenue: Long = 0L
    )
    val pkgMap = linkedMapOf<String, PkgAcc>()

    orders.forEach { order ->
        val receivedTs = parseOrderDateMillis(order.receivedAt)
        val receivedBucket = if (receivedTs != null) bucketIndexFor(receivedTs) else -1
        val orderPrice = orderTotalPrice(order.id)
        val isPaid = order.paymentStatus.equals("paid", ignoreCase = true)

        if (receivedBucket >= 0) {
            val exactDay = if (receivedTs != null) exactDayIndexFor(receivedTs) else -1
            if (order.isDeliveryNeeded) {
                antarCounts[receivedBucket] += 1
                if (exactDay >= 0) fullDayAntar[exactDay] += 1
            } else {
                regCounts[receivedBucket] += 1
                if (exactDay >= 0) fullDayReg[exactDay] += 1
            }

            if (!isPaid) {
                totalUnpaidAmount += orderPrice
            }

            // Aggregate items for this order into package charts
            itemsByOrderId[order.id].orEmpty().forEach { item ->
                val pkgName = item.packageName?.takeIf { it.isNotBlank() } ?: "Paket #${item.packageId ?: 0}"
                val isHelai = (item.clothesAmount ?: 0) > 0 && (item.weightKg ?: 0.0) <= 0.0
                val unit = if (isHelai) "helai" else "kg"
                val qty = if (isHelai) (item.clothesAmount ?: 0).toFloat() else (item.weightKg ?: 0.0).toFloat()
                val itemRev = ((item.weightKg ?: 0.0) * (item.pricePerKg ?: 0.0) +
                    (item.clothesAmount ?: 0) * (item.pricePerClothes ?: 0.0)).toLong()

                val key = "$pkgName||$unit"
                val acc = pkgMap.getOrPut(key) {
                    PkgAcc(pkgName, unit, FloatArray(bucketCount))
                }
                acc.dailyQty[receivedBucket] += qty
                acc.revenue += itemRev
            }
        }

        // Income per hari (yang masuk di hari itu saja)
        if (isPaid) {
            val paidTs = parseOrderDateMillis(order.completedAt) ?: receivedTs
            val paidBucket = if (paidTs != null) bucketIndexFor(paidTs) else -1
            if (paidBucket >= 0) {
                dayIncomes[paidBucket] += orderPrice
                totalPaidRevenue += orderPrice
            }
            val exactPaidDay = if (paidTs != null) exactDayIndexFor(paidTs) else -1
            if (exactPaidDay >= 0) {
                fullDayIncome[exactPaidDay] += orderPrice
            }
        }
    }

    val labels = bucketStarts.map { shortFmt.format(Date(it)) }
    val dailyOrders = (0 until bucketCount).map { i ->
        DailyOrderMetric(
            dateLabel = labels[i],
            regularCount = regCounts[i],
            antarCount = antarCounts[i],
            jemputCount = jemputCounts[i],
            income = dayIncomes[i]
        )
    }

    val palette = listOf(
        0xFF2563EB.toInt(),
        0xFF0EA5E9.toInt(),
        0xFF8B5CF6.toInt(),
        0xFF10B981.toInt(),
        0xFFF59E0B.toInt(),
        0xFFEC4899.toInt()
    )
    val packageCharts = pkgMap.values.mapIndexed { idx, acc ->
        PackageChartData(
            packageName = acc.name,
            unit = acc.unit,
            colorHex = palette[idx % palette.size],
            dailyMetrics = labels.mapIndexed { dIdx, lbl ->
                DailyPackageMetric(lbl, acc.dailyQty[dIdx])
            },
            totalRevenue = acc.revenue
        )
    }

    val fullDayFmt = SimpleDateFormat("dd/MM/yyyy", idLocale)
    val fullDailyRows = (0 until totalDays).map { d ->
        DailyOrderMetric(
            dateLabel = fullDayFmt.format(Date(rangeStart + d * dayMillis)),
            regularCount = fullDayReg[d],
            antarCount = fullDayAntar[d],
            jemputCount = fullDayJemput[d],
            income = fullDayIncome[d]
        )
    }

    return DummyReportData(
        startDateMillis = rangeStart,
        endDateMillis = rangeEnd,
        dateRangeLabel = "$startLabel - $endLabel",
        generatedAtLabel = timeFmt.format(Date()),
        dailyOrders = dailyOrders,
        packageCharts = packageCharts,
        totalPaidRevenue = totalPaidRevenue,
        totalUnpaidAmount = totalUnpaidAmount,
        fullDailyRows = fullDailyRows
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDateRangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (startMillis: Long, endMillis: Long) -> Unit
) {
    val state = rememberDateRangePickerState()
    val startMillis = state.selectedStartDateMillis
    val endMillis = state.selectedEndDateMillis
    val isValid = startMillis != null && endMillis != null

    val pickerColors = DatePickerDefaults.colors(
        containerColor = AppColors.Surface,
        titleContentColor = AppColors.TextMain,
        headlineContentColor = AppColors.PrimaryApp,
        weekdayContentColor = AppColors.TextSecondary,
        subheadContentColor = AppColors.TextMain,
        yearContentColor = AppColors.TextMain,
        currentYearContentColor = AppColors.PrimaryApp,
        selectedYearContentColor = Color.White,
        selectedYearContainerColor = AppColors.PrimaryApp,
        dayContentColor = AppColors.TextMain,
        selectedDayContentColor = Color.White,
        selectedDayContainerColor = AppColors.PrimaryApp,
        todayContentColor = AppColors.PrimaryApp,
        todayDateBorderColor = AppColors.PrimaryApp,
        dayInSelectionRangeContainerColor = AppColors.PrimaryApp.copy(alpha = 0.14f),
        dayInSelectionRangeContentColor = AppColors.PrimaryApp
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        colors = pickerColors,
        confirmButton = {
            Button(
                onClick = {
                    if (startMillis != null && endMillis != null) {
                        onConfirm(startMillis, endMillis)
                    }
                },
                enabled = isValid,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.PrimaryApp,
                    contentColor = Color.White
                )
            ) {
                Text("Buat Laporan", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = AppColors.TextSecondary)
            }
        }
    ) {
        DateRangePicker(
            state = state,
            showModeToggle = false,
            colors = pickerColors,
            title = {
                Text(
                    text = "Pilih Rentang Tanggal Laporan",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextMain,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
        )
    }
}

@Composable
fun ReportPreviewDialog(
    report: DummyReportData,
    onDismiss: () -> Unit,
    onSavePdf: () -> Unit,
    onShareWhatsApp: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(16.dp)
        ) {
            Text(
                text = "Preview Laporan Lengkap",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextMain
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Periode: ${report.dateRangeLabel}",
                fontSize = 13.sp,
                color = AppColors.TextSecondary
            )
            Text(
                text = "PDF berisi grafik lengkap (multi-halaman A4)",
                fontSize = 11.sp,
                color = Color(0xFF9CA3AF)
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color(0xFFE5E7EB))
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Ringkasan
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF3F6FF))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Ringkasan Periode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.PrimaryApp
                        )
                        PreviewRow("Total Income Masuk", formatRupiahReport(report.totalPaidRevenue), Color(0xFF15803D))
                        PreviewRow("Rata-rata Income / Hari", formatRupiahReport(report.averageDailyIncome))
                        PreviewRow("Total Orderan", "${report.totalOrders} Pesanan")
                        PreviewRow("Tagihan Belum Lunas", formatRupiahReport(report.totalUnpaidAmount), Color(0xFFB45309))
                    }
                }

                // Preview Mini Chart: Income Per Hari
                PreviewMiniBarSection(
                    title = "Income Per Hari",
                    labels = report.dailyOrders.map { it.dateLabel },
                    values = report.dailyOrders.map { it.income.toFloat() },
                    valueFormatter = { formatShortRupiah(it.toLong()) },
                    barColor = Color(0xFF10B981)
                )

                // Preview Mini Chart: Orderan Per Hari
                PreviewMiniBarSection(
                    title = "Total Orderan Per Hari",
                    labels = report.dailyOrders.map { it.dateLabel },
                    values = report.dailyOrders.map { it.totalCount.toFloat() },
                    valueFormatter = { it.toInt().toString() },
                    barColor = AppColors.PrimaryApp
                )

                // Preview Mini Chart per Paket
                if (report.packageCharts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Belum ada data paket pada rentang tanggal ini.",
                            fontSize = 12.sp,
                            color = AppColors.TextSecondary
                        )
                    }
                } else {
                    report.packageCharts.forEach { pkg ->
                        PreviewMiniBarSection(
                            title = "${pkg.packageName} (${formatQty(pkg.totalQuantity, pkg.unit)})",
                            labels = pkg.dailyMetrics.map { it.dateLabel },
                            values = pkg.dailyMetrics.map { it.quantity },
                            valueFormatter = {
                                if (it % 1f == 0f) it.toInt().toString()
                                else String.format(Locale.forLanguageTag("id-ID"), "%.1f", it)
                            },
                            barColor = Color(pkg.colorHex)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Text("Tutup", fontSize = 11.sp, maxLines = 1)
                }
                Button(
                    onClick = onSavePdf,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.PrimaryApp)
                ) {
                    Text("Simpan PDF", color = Color.White, fontSize = 11.sp, maxLines = 1)
                }
                Button(
                    onClick = onShareWhatsApp,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Text("Kirim WA", color = Color.White, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PreviewMiniBarSection(
    title: String,
    labels: List<String>,
    values: List<Float>,
    valueFormatter: (Float) -> String,
    barColor: Color
) {
    val maxVal = max(values.maxOrNull() ?: 1f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            labels.forEachIndexed { idx, label ->
                val v = values[idx]
                val ratio = if (v > 0f) (v / maxVal).coerceIn(0.08f, 1f) else 0.03f
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = valueFormatter(v),
                        fontSize = 8.sp,
                        color = Color(0xFF4B5563),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height((42f * ratio).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (v > 0f) barColor else Color(0xFFE5E7EB))
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        fontSize = 8.sp,
                        color = Color(0xFF6B7280),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    label: String,
    value: String,
    valueColor: Color = Color(0xFF111827)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = Color(0xFF374151))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

/* -------------------------------------------------------------------------- */
/*  PDF GENERATOR DENGAN CHART VISUAL (MULTI-HALAMAN A4)                      */
/* -------------------------------------------------------------------------- */

fun saveReportAsPdf(context: Context, report: DummyReportData): Result<Pair<String, File>> {
    return try {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1

        val bgPaint = Paint().apply { color = 0xFFF8FAFC.toInt() }
        val cardPaint = Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = 0xFFE2E8F0.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
            isAntiAlias = true
        }
        val headerBgPaint = Paint().apply { color = 0xFF1E3A8A.toInt(); isAntiAlias = true }
        val whiteTitlePaint = Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSubPaint = Paint().apply {
            color = 0xFFDBEAFE.toInt()
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionTitlePaint = Paint().apply {
            color = 0xFF0F172A.toInt()
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = 0xFF64748B.toInt()
            textSize = 9.5f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = 0xFF0F172A.toInt()
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        fun startNewPage(): Pair<PdfDocument.Page, Canvas> {
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create()
            val page = pdfDocument.startPage(info)
            val canvas = page.canvas
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
            return page to canvas
        }

        fun drawFooter(canvas: Canvas, currentPage: Int) {
            val footerPaint = Paint().apply {
                color = 0xFF94A3B8.toInt()
                textSize = 8.5f
                isAntiAlias = true
            }
            canvas.drawText("BPP Laundry • Laporan Periode ${report.dateRangeLabel}", 32f, 820f, footerPaint)
            footerPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Halaman $currentPage", pageWidth - 32f, 820f, footerPaint)
        }

        // ==================== HALAMAN 1: RINGKASAN & INCOME PER HARI ====================
        val (page1, c1) = startNewPage()

        c1.drawRoundRect(RectF(28f, 28f, 567f, 108f), 12f, 12f, headerBgPaint)
        c1.drawText("LAPORAN OPERASIONAL & KEUANGAN", 44f, 58f, whiteTitlePaint)
        c1.drawText("BPP Laundry  •  Periode: ${report.dateRangeLabel}", 44f, 78f, whiteSubPaint)
        c1.drawText("Dicetak: ${report.generatedAtLabel}", 44f, 94f, whiteSubPaint)

        val kpis = listOf(
            Triple("Total Income Masuk", formatRupiahReport(report.totalPaidRevenue), 0xFF15803D.toInt()),
            Triple("Rata-rata Income / Hari", formatRupiahReport(report.averageDailyIncome), 0xFF2563EB.toInt()),
            Triple("Total Orderan Masuk", "${report.totalOrders} Pesanan", 0xFF0F172A.toInt()),
            Triple("Tagihan Belum Lunas", formatRupiahReport(report.totalUnpaidAmount), 0xFFB45309.toInt())
        )
        kpis.forEachIndexed { idx, (title, valStr, accentColor) ->
            val col = idx % 2
            val row = idx / 2
            val left = 28f + col * 274f
            val top = 124f + row * 68f
            val rect = RectF(left, top, left + 265f, top + 58f)
            c1.drawRoundRect(rect, 10f, 10f, cardPaint)
            c1.drawRoundRect(rect, 10f, 10f, borderPaint)

            val accentPaint = Paint().apply { color = accentColor; isAntiAlias = true }
            c1.drawRoundRect(RectF(left + 10f, top + 12f, left + 14f, top + 46f), 2f, 2f, accentPaint)
            c1.drawText(title, left + 24f, top + 24f, labelPaint)
            valuePaint.color = accentColor
            c1.drawText(valStr, left + 24f, top + 44f, valuePaint)
        }

        drawSingleBarChartCard(
            canvas = c1,
            cardRect = RectF(28f, 274f, 567f, 540f),
            title = "Grafik Income Per Hari (Pendapatan Masuk)",
            subtitle = "Menampilkan total pendapatan yang masuk pada masing-masing hari",
            labels = report.dailyOrders.map { it.dateLabel },
            values = report.dailyOrders.map { it.income.toFloat() },
            barColor = 0xFF10B981.toInt(),
            valueFormatter = { formatShortRupiah(it.toLong()) }
        )

        drawSingleBarChartCard(
            canvas = c1,
            cardRect = RectF(28f, 556f, 567f, 796f),
            title = "Grafik Total Orderan Seluruhnya Per Hari",
            subtitle = "Total orderan yang masuk setiap hari",
            labels = report.dailyOrders.map { it.dateLabel },
            values = report.dailyOrders.map { it.totalCount.toFloat() },
            barColor = 0xFF2563EB.toInt(),
            valueFormatter = { "${it.toInt()}" }
        )

        drawFooter(c1, 1)
        pdfDocument.finishPage(page1)

        // ==================== HALAMAN 2+: GRAFIK PER PAKET LAYANAN ====================
        val chunkedPackages = report.packageCharts.chunked(2)
        chunkedPackages.forEachIndexed { chunkIdx, pair ->
            val (pkgPage, cp) = startNewPage()
            val currentPageNum = 2 + chunkIdx
            cp.drawText("Grafik Volume Per Paket Layanan (Per Hari)", 28f, 48f, sectionTitlePaint)
            cp.drawText("Total berat (kg) atau jumlah (helai) per hari untuk masing-masing paket", 28f, 64f, labelPaint)

            pair.forEachIndexed { idx, pkg ->
                val top = 84f + idx * 360f
                val bottom = top + 340f
                drawSingleBarChartCard(
                    canvas = cp,
                    cardRect = RectF(28f, top, 567f, bottom),
                    title = "${pkg.packageName} (${pkg.unit}) — Total: ${formatQty(pkg.totalQuantity, pkg.unit)}",
                    subtitle = "Estimasi Pendapatan Paket: ${formatRupiahReport(pkg.totalRevenue)}",
                    labels = pkg.dailyMetrics.map { it.dateLabel },
                    values = pkg.dailyMetrics.map { it.quantity },
                    barColor = pkg.colorHex,
                    valueFormatter = { formatQty(it, pkg.unit) }
                )
            }

            drawFooter(cp, currentPageNum)
            pdfDocument.finishPage(pkgPage)
        }

        // ==================== HALAMAN AKHIR: TABEL REKAP HARIAN LENGKAP ====================
        if (report.fullDailyRows.isNotEmpty()) {
            var (tblPage, ct) = startNewPage()
            var tblPageNum = pageNumber - 1

            fun drawTableHeader(canvas: Canvas, topY: Float): Float {
                val hdrBg = Paint().apply { color = 0xFF1E3A8A.toInt(); isAntiAlias = true }
                val hdrTxt = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 9f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                canvas.drawRect(28f, topY, 567f, topY + 22f, hdrBg)
                canvas.drawText("Tanggal", 36f, topY + 14f, hdrTxt)
                canvas.drawText("Pemasukan", 220f, topY + 14f, hdrTxt)
                canvas.drawText("Total Pesanan", 420f, topY + 14f, hdrTxt)
                return topY + 22f
            }

            ct.drawText("Tabel Rekap Harian Lengkap", 28f, 48f, sectionTitlePaint)
            ct.drawText("Periode ${report.dateRangeLabel} (${report.fullDailyRows.size} hari, tanpa hari yang terlewati)", 28f, 64f, labelPaint)
            var y = drawTableHeader(ct, 78f)

            val rowEvenPaint = Paint().apply { color = android.graphics.Color.WHITE }
            val rowOddPaint = Paint().apply { color = 0xFFF1F5F9.toInt() }
            val cellPaint = Paint().apply { color = 0xFF0F172A.toInt(); textSize = 8.5f; isAntiAlias = true }

            report.fullDailyRows.forEachIndexed { idx, row ->
                if (y > 785f) {
                    drawFooter(ct, tblPageNum)
                    pdfDocument.finishPage(tblPage)
                    val next = startNewPage()
                    tblPage = next.first
                    ct = next.second
                    tblPageNum = pageNumber - 1
                    ct.drawText("Tabel Rekap Harian Lengkap (Lanjutan)", 28f, 48f, sectionTitlePaint)
                    y = drawTableHeader(ct, 64f)
                }

                ct.drawRect(28f, y, 567f, y + 20f, if (idx % 2 == 0) rowEvenPaint else rowOddPaint)
                ct.drawText(row.dateLabel, 36f, y + 13f, cellPaint)
                ct.drawText(formatRupiahReport(row.income), 220f, y + 13f, cellPaint)
                ct.drawText("${row.totalCount}", 420f, y + 13f, cellPaint)
                y += 20f
            }

            drawFooter(ct, tblPageNum)
            pdfDocument.finishPage(tblPage)
        }

        val uniqId = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        val safeRange = report.dateRangeLabel.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val fileName = "BPP laundry-Laporan-$safeRange-$uniqId.pdf"

        val cacheFile = File(context.cacheDir, fileName)
        FileOutputStream(cacheFile).use { out ->
            pdfDocument.writeTo(out)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Gagal membuat file di Downloads")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                cacheFile.inputStream().use { input -> input.copyTo(out) }
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val file = File(dir, fileName)
            cacheFile.copyTo(file, overwrite = true)
        }
        pdfDocument.close()
        Result.success(fileName to cacheFile)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun showPdfGeneratedNotification(
    context: Context,
    pdfFile: File,
    fileName: String,
    dateRangeLabel: String
) {
    val channelId = "bpp_laundry_reports"
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            "Laporan PDF",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi saat laporan PDF selesai dibuat"
        }
        manager.createNotificationChannel(channel)
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        pdfFile
    )
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        System.currentTimeMillis().toInt(),
        viewIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle("Laporan PDF Telah Dibuat")
        .setContentText("$fileName • Ketuk untuk membuka")
        .setStyle(
            NotificationCompat.BigTextStyle()
                .bigText("Laporan periode $dateRangeLabel ($fileName) siap. Ketuk untuk melihat isi file.")
        )
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    manager.notify(1001, notification)
}

fun shareReportPdfViaWhatsAppIntent(
    context: Context,
    pdfFile: File,
    dateRangeLabel: String
) {
    val prefs = context.getSharedPreferences("bpp_laundry_wa_prefs", Context.MODE_PRIVATE)
    val rawPhone = prefs.getString("report_destination_number", "")?.trim().orEmpty()
    val digits = rawPhone.filter { it.isDigit() }
    val normalizedPhone = when {
        digits.startsWith("0") -> "62" + digits.drop(1)
        else -> digits
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        pdfFile
    )

    val waIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Laporan BPP Laundry\nPeriode: $dateRangeLabel")
        if (normalizedPhone.isNotEmpty()) {
            putExtra("jid", "$normalizedPhone@s.whatsapp.net")
        }
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    try {
        context.startActivity(waIntent)
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Laporan BPP Laundry\nPeriode: $dateRangeLabel")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(fallback, "Bagikan Laporan PDF"))
    }
}

private fun drawSingleBarChartCard(
    canvas: Canvas,
    cardRect: RectF,
    title: String,
    subtitle: String,
    labels: List<String>,
    values: List<Float>,
    barColor: Int,
    valueFormatter: (Float) -> String
) {
    val cardPaint = Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val borderPaint = Paint().apply {
        color = 0xFFE2E8F0.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
        isAntiAlias = true
    }
    canvas.drawRoundRect(cardRect, 12f, 12f, cardPaint)
    canvas.drawRoundRect(cardRect, 12f, 12f, borderPaint)

    val titlePaint = Paint().apply {
        color = 0xFF0F172A.toInt()
        textSize = 11.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    val subPaint = Paint().apply {
        color = 0xFF64748B.toInt()
        textSize = 9f
        isAntiAlias = true
    }
    canvas.drawText(title, cardRect.left + 16f, cardRect.top + 22f, titlePaint)
    val chartTop = if (subtitle.isNotEmpty()) {
        canvas.drawText(subtitle, cardRect.left + 16f, cardRect.top + 35f, subPaint)
        cardRect.top + 52f
    } else {
        cardRect.top + 36f
    }

    val chartLeft = cardRect.left + 20f
    val chartRight = cardRect.right - 20f
    val chartBottom = cardRect.bottom - 24f
    val chartHeight = (chartBottom - chartTop).coerceAtLeast(30f)

    val gridPaint = Paint().apply {
        color = 0xFFF1F5F9.toInt()
        strokeWidth = 1f
        isAntiAlias = true
    }
    for (g in 0..3) {
        val gy = chartTop + (chartHeight * g / 3f)
        canvas.drawLine(chartLeft, gy, chartRight, gy, gridPaint)
    }

    val count = labels.size.coerceAtLeast(1)
    val slotWidth = (chartRight - chartLeft) / count
    val barWidth = (slotWidth * 0.52f).coerceIn(10f, 32f)
    val maxVal = max(values.maxOrNull() ?: 1f, 1f)

    val barPaint = Paint().apply { color = barColor; isAntiAlias = true }
    val valTextPaint = Paint().apply {
        color = 0xFF334155.toInt()
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }
    val xLabelPaint = Paint().apply {
        color = 0xFF64748B.toInt()
        textSize = 8f
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    labels.forEachIndexed { idx, label ->
        val v = values[idx]
        val ratio = (v / maxVal).coerceIn(0f, 1f)
        val barH = (chartHeight * ratio).coerceAtLeast(if (v > 0f) 4f else 0f)
        val cx = chartLeft + slotWidth * idx + slotWidth / 2f
        val left = cx - barWidth / 2f
        val right = cx + barWidth / 2f
        val top = chartBottom - barH

        canvas.drawRoundRect(RectF(left, top, right, chartBottom), 4f, 4f, barPaint)
        canvas.drawText(valueFormatter(v), cx, top - 4f, valTextPaint)
        canvas.drawText(label, cx, chartBottom + 13f, xLabelPaint)
    }
}

private fun drawGroupedOrderChartCard(
    canvas: Canvas,
    cardRect: RectF,
    dailyOrders: List<DailyOrderMetric>
) {
    val cardPaint = Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
    val borderPaint = Paint().apply {
        color = 0xFFE2E8F0.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
        isAntiAlias = true
    }
    canvas.drawRoundRect(cardRect, 12f, 12f, cardPaint)
    canvas.drawRoundRect(cardRect, 12f, 12f, borderPaint)

    val titlePaint = Paint().apply {
        color = 0xFF0F172A.toInt()
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    canvas.drawText("Perbandingan Orderan: Reguler vs Antar vs Jemput", cardRect.left + 16f, cardRect.top + 24f, titlePaint)

    val legends = listOf(
        "Reguler" to 0xFF2563EB.toInt(),
        "Antar" to 0xFF10B981.toInt(),
        "Jemput" to 0xFFF59E0B.toInt()
    )
    var lx = cardRect.left + 16f
    val ly = cardRect.top + 42f
    val legendTextPaint = Paint().apply { color = 0xFF475569.toInt(); textSize = 9f; isAntiAlias = true }
    legends.forEach { (name, color) ->
        val dotPaint = Paint().apply { this.color = color; isAntiAlias = true }
        canvas.drawCircle(lx + 4f, ly - 3f, 4f, dotPaint)
        canvas.drawText(name, lx + 12f, ly, legendTextPaint)
        lx += 70f
    }

    val chartTop = cardRect.top + 62f
    val chartLeft = cardRect.left + 20f
    val chartRight = cardRect.right - 20f
    val chartBottom = cardRect.bottom - 26f
    val chartHeight = (chartBottom - chartTop).coerceAtLeast(40f)

    val gridPaint = Paint().apply { color = 0xFFF1F5F9.toInt(); strokeWidth = 1f }
    for (g in 0..4) {
        val gy = chartTop + (chartHeight * g / 4f)
        canvas.drawLine(chartLeft, gy, chartRight, gy, gridPaint)
    }

    val maxVal = max(
        dailyOrders.maxOfOrNull { max(it.regularCount, max(it.antarCount, it.jemputCount)) } ?: 1,
        1
    ).toFloat()

    val count = dailyOrders.size.coerceAtLeast(1)
    val slotWidth = (chartRight - chartLeft) / count
    val subBarWidth = (slotWidth * 0.22f).coerceIn(5f, 12f)
    val gap = 2f

    val regPaint = Paint().apply { color = 0xFF2563EB.toInt(); isAntiAlias = true }
    val antarPaint = Paint().apply { color = 0xFF10B981.toInt(); isAntiAlias = true }
    val jemputPaint = Paint().apply { color = 0xFFF59E0B.toInt(); isAntiAlias = true }
    val xLabelPaint = Paint().apply {
        color = 0xFF64748B.toInt()
        textSize = 8f
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    dailyOrders.forEachIndexed { idx, day ->
        val cx = chartLeft + slotWidth * idx + slotWidth / 2f
        val totalGroupWidth = subBarWidth * 3 + gap * 2
        val startX = cx - totalGroupWidth / 2f

        val bars = listOf(
            day.regularCount to regPaint,
            day.antarCount to antarPaint,
            day.jemputCount to jemputPaint
        )
        bars.forEachIndexed { bIdx, (v, paint) ->
            val bh = (chartHeight * (v / maxVal)).coerceAtLeast(if (v > 0) 3f else 0f)
            val bx = startX + bIdx * (subBarWidth + gap)
            canvas.drawRoundRect(RectF(bx, chartBottom - bh, bx + subBarWidth, chartBottom), 2.5f, 2.5f, paint)
        }
        canvas.drawText(day.dateLabel, cx, chartBottom + 14f, xLabelPaint)
    }
}
