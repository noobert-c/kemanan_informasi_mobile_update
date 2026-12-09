package com.example.bpp_laundry

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.example.bpp_laundry.data.model.DokuQrisRequest
import com.example.bpp_laundry.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.URLEncoder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.example.bpp_laundry.ui.layout.AppMainLayout
import kotlin.random.Random

private object PaymentColors {
    val Primary = Color(0xFF0F766E)
    val OnPrimary = Color.White
    val Surface = Color.White
    val Border = Color(0xFFE2E8F0)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
    val NoticeBackground = Color(0xFFFEF3C7)
    val NoticeContent = Color(0xFFB45309)
    val QrDark = Color(0xFF0F172A)
}

private val Inter: FontFamily = FontFamily.Default
private val CardShape = RoundedCornerShape(16.dp)
private val ButtonShape = RoundedCornerShape(12.dp)
private val ContentMaxWidth = 520.dp
private val QrFrameMaxSize = 260.dp
private const val QrInnerFraction = 160f / 260f

/* -------------------------------------------------------------------------- */
/*  Model UI                                                                  */
/* -------------------------------------------------------------------------- */

data class PaymentQrUiState(
    val amountLabel: String = "Total Pembayaran",
    val amount: String = "Rp 0",
    val packageType: String = "-",
    val weight: String? = null,
    val clothesAmount: String? = null,
    val customerName: String? = null,
    val qrSeed: String = "QR-PAYMENT",
)

/* -------------------------------------------------------------------------- */
/*  Screen Utama dengan AppMainLayout                                         */
/* -------------------------------------------------------------------------- */

@Composable
fun PaymentQrScreen(
    state: PaymentQrUiState = PaymentQrUiState(),
    onBackClick: () -> Unit = {},
    onPaymentConfirmed: () -> Unit = {},
    confirmButtonLabel: String = "Konfirmasi Pembayaran Selesai",
) {
    AppMainLayout(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PaymentColors.Surface)
                        .border(1.dp, PaymentColors.Border, CircleShape)
                        .clickable(role = Role.Button, onClick = onBackClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Kembali",
                        tint = PaymentColors.Text,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = "Pembayaran QRIS",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = PaymentColors.Text,
                    ),
                )
            }
        },
        horizontalPadding = 20.dp,
        verticalPadding = 16.dp,
        contentGap = 16.dp,
        bottomBarHeight = 84.dp,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(ButtonShape)
                        .background(PaymentColors.Primary)
                        .clickable(role = Role.Button, onClick = onPaymentConfirmed),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = confirmButtonLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = PaymentColors.OnPrimary,
                        ),
                    )
                }
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = ContentMaxWidth)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PaymentCard(state = state)
            }
        }
    )
}

/* -------------------------------------------------------------------------- */
/*  Kartu Pembayaran                                                          */
/* -------------------------------------------------------------------------- */

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaymentCard(state: PaymentQrUiState) {
    var paymentUrl by remember { mutableStateOf<String?>(null) }
    var isLoadingQr by remember { mutableStateOf(true) }
    var qrError by remember { mutableStateOf<String?>(null) }

    val numericAmount = remember(state.amount) {
        state.amount.filter { it.isDigit() }.toLongOrNull() ?: 0L
    }

    LaunchedEffect(state.qrSeed, numericAmount) {
        if (numericAmount <= 0L) {
            isLoadingQr = false
            return@LaunchedEffect
        }
        isLoadingQr = true
        qrError = null
        try {
            val res = RetrofitClient.instance.createDokuQris(
                DokuQrisRequest(
                    orderCode = state.qrSeed,
                    amount = numericAmount,
                    customerName = state.customerName ?: "Pelanggan"
                )
            )
            val url = res.body()?.paymentUrl ?: res.body()?.qrData
            if (res.isSuccessful && res.body()?.success == true && !url.isNullOrBlank()) {
                paymentUrl = url
            } else {
                val errJson = res.errorBody()?.string()
                val errMsg = try {
                    org.json.JSONObject(errJson ?: "{}").optString("message").takeIf { it.isNotBlank() }
                } catch (_: Exception) { null }
                qrError = res.body()?.message ?: errMsg ?: "Gagal memuat QR DOKU (HTTP ${res.code()})"
            }
        } catch (e: Exception) {
            qrError = "Koneksi gagal: ${e.message}"
        } finally {
            isLoadingQr = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(PaymentColors.Surface)
            .border(1.dp, PaymentColors.Border, CardShape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Nominal pembayaran
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = state.amountLabel,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = PaymentColors.Muted,
                ),
            )
            Text(
                text = state.amount,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = PaymentColors.Primary,
                ),
            )
        }

        if (isLoadingQr) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, PaymentColors.Border, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PaymentColors.Primary)
            }
        } else if (paymentUrl != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(760.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, PaymentColors.Border, RoundedCornerShape(16.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            isNestedScrollingEnabled = true
                            setInitialScale(85)
                            setOnTouchListener { v, _ ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                false
                            }
                            webViewClient = WebViewClient()
                            loadUrl(paymentUrl!!)
                        }
                    },
                    update = { webView ->
                        if (webView.url != paymentUrl) {
                            webView.loadUrl(paymentUrl!!)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(760.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PaymentColors.NoticeBackground)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = qrError ?: "QR DOKU belum tersedia.",
                    color = PaymentColors.NoticeContent,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (false) {
        // Catatan simulasi QR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PaymentColors.NoticeBackground)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = PaymentColors.NoticeContent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Scan QRIS di atas untuk menyelesaikan pembayaran laundry.",
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = PaymentColors.NoticeContent,
                ),
            )
        }

        // Informasi rincian pesanan laundry di bagian bawah
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PaymentColors.Border),
            )

            if (!state.customerName.isNullOrBlank()) {
                InfoRow(label = "Pelanggan", value = state.customerName)
            }

            // Tipe paket
            InfoRow(label = "Tipe paket", value = state.packageType)

            // Berat pakaian (kalau ada)
            if (!state.weight.isNullOrBlank()) {
                InfoRow(label = "Berat pakaian", value = state.weight)
            }

            // Helai pakaian (kalau ada)
            if (!state.clothesAmount.isNullOrBlank()) {
                InfoRow(label = "Helai pakaian", value = state.clothesAmount)
            }
        }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = PaymentColors.Muted,
            ),
        )
        Text(
            text = value,
            textAlign = TextAlign.End,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = PaymentColors.Text,
            ),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Bingkai QR Code                                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun QrFrame(seed: String) {
    Box(
        modifier = Modifier
            .widthIn(max = QrFrameMaxSize)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CardShape)
            .background(PaymentColors.Surface)
            .border(1.dp, PaymentColors.Border, CardShape),
        contentAlignment = Alignment.Center,
    ) {
        SimulatedQr(
            seed = seed,
            modifier = Modifier
                .fillMaxWidth(QrInnerFraction)
                .aspectRatio(1f),
        )
    }
}

@Composable
private fun SimulatedQr(seed: String, modifier: Modifier = Modifier) {
    val modules = 21
    val grid = remember(seed) {
        val random = Random(seed.hashCode())
        Array(modules) { BooleanArray(modules) { random.nextBoolean() } }
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = "Kode QRIS" },
    ) {
        val cell = size.width / modules

        fun isFinderArea(r: Int, c: Int) =
            (r < 7 && c < 7) || (r < 7 && c >= modules - 7) || (r >= modules - 7 && c < 7)

        fun finderDark(r: Int, c: Int): Boolean {
            val lr = if (r >= modules - 7) r - (modules - 7) else r
            val lc = if (c >= modules - 7) c - (modules - 7) else c
            return lr == 0 || lr == 6 || lc == 0 || lc == 6 || (lr in 2..4 && lc in 2..4)
        }

        for (r in 0 until modules) {
            for (c in 0 until modules) {
                val dark = if (isFinderArea(r, c)) finderDark(r, c) else grid[r][c]
                if (dark) {
                    drawRect(
                        color = PaymentColors.QrDark,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 0.5f, cell + 0.5f),
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Preview                                                                   */
/* -------------------------------------------------------------------------- */

@Preview(name = "Phone 390x852", widthDp = 390, heightDp = 852, showBackground = true)
@Composable
private fun PaymentQrPhonePreview() = PaymentQrScreen()
