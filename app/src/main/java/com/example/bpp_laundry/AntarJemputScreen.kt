package com.example.bpp_laundry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.CircularProgressIndicator
import com.example.bpp_laundry.data.repository.DeliveryRepository
import com.example.bpp_laundry.data.repository.OrderRepository
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.bpp_laundry.ui.layout.AppMainLayout
import com.example.bpp_laundry.ui.theme.AppColors

/* ------------------------------------------------------------------ */
/* Design tokens                                                       */
/* ------------------------------------------------------------------ */

private object LF {
    val Background = Color(0xFFF8FAFC)
    val Surface = Color(0xFFFFFFFF)
    val ChipAntar = Color(0xFFF8FAFC)
    val Border = Color(0xFFE2E8F0)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF64748B)
    val Brand = Color(0xFF0F766E)
    val BrandTint = Color(0xFFCCFBF1)
    val Shadow = Color(0xFF0F1729).copy(alpha = 0.25f)

    val Inter: FontFamily = FontFamily.Default
}

private fun inter(size: Int, weight: FontWeight, lineHeight: Int? = null, color: Color = LF.TextPrimary) =
    TextStyle(
        fontFamily = LF.Inter,
        fontSize = size.sp,
        fontWeight = weight,
        color = color,
        lineHeight = lineHeight?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
    )

/* ------------------------------------------------------------------ */
/* Model                                                               */
/* ------------------------------------------------------------------ */

enum class JenisTugas(val label: String) { JEMPUT("Jemput"), ANTAR("Antar") }

enum class FilterTugas(val label: String) { SEMUA("Semua"), JEMPUT("Jemput"), ANTAR("Antar") }

data class PesananItem(
    val kode: String,
    val paket: String,
)

data class TujuanAntarJemput(
    val id: String,
    val namaPelanggan: String,
    val jenis: JenisTugas,
    val jarak: String,
    val patokan: String,
    val deskripsi: String? = null,
    val pesanan: List<PesananItem> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
)

private val sampleTujuan = emptyList<TujuanAntarJemput>()

/* ------------------------------------------------------------------ */
/* Screen                                                              */
/* ------------------------------------------------------------------ */

@Composable
fun AntarJemputScreen(
    tujuanList: List<TujuanAntarJemput>? = null,
    onBack: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onBukaRute: (TujuanAntarJemput) -> Unit = {},
    onBukaPesanan: (TujuanAntarJemput, PesananItem) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val deliveryRepo = remember { DeliveryRepository() }
    var loadedTujuan by remember { mutableStateOf<List<TujuanAntarJemput>>(emptyList()) }
    var isLoading by remember { mutableStateOf(tujuanList == null) }
    var pendingRouteTujuan by remember { mutableStateOf<TujuanAntarJemput?>(null) }

    // Helper fungsi untuk membuka navigasi rute Google Maps langsung aktif dari GPS device
    val launchGoogleMapsRoute: (TujuanAntarJemput) -> Unit = { target ->
        val destLat = target.latitude ?: -5.1415
        val destLng = target.longitude ?: 119.4385

        // Dapatkan lokasi GPS saat ini jika izin tersedia
        var currentLat: Double? = null
        var currentLng: Double? = null
        try {
            val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? LocationManager
            val lastLoc = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (lastLoc != null) {
                currentLat = lastLoc.latitude
                currentLng = lastLoc.longitude
            }
        } catch (_: SecurityException) {}

        // Buat Intent navigasi Google Maps langsung aktif (turn-by-turn driving navigation)
        // Format navigasi langsung: google.navigation:q=destLat,destLng&mode=d
        // atau jika ada origin GPS: https://www.google.com/maps/dir/?api=1&origin=curLat,curLng&destination=destLat,destLng&travelmode=driving
        val gmmNavUri = if (currentLat != null && currentLng != null) {
            Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$currentLat,$currentLng&destination=$destLat,$destLng&travelmode=driving&dir_action=navigate")
        } else {
            Uri.parse("google.navigation:q=$destLat,$destLng&mode=d")
        }

        val mapIntent = Intent(Intent.ACTION_VIEW, gmmNavUri).apply {
            setPackage("com.google.android.apps.maps")
        }

        try {
            if (mapIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapIntent)
            } else {
                // Fallback jika app Google Maps tidak terpasang (buka browser/maps umum)
                val fallbackUri = if (currentLat != null && currentLng != null) {
                    Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$currentLat,$currentLng&destination=$destLat,$destLng&travelmode=driving&dir_action=navigate")
                } else {
                    Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng&travelmode=driving&dir_action=navigate")
                }
                context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri))
            }
        } catch (e: Exception) {
            // Intent universal
            val universalUri = Uri.parse("geo:$destLat,$destLng?q=$destLat,$destLng(${Uri.encode(target.namaPelanggan)})")
            context.startActivity(Intent(Intent.ACTION_VIEW, universalUri))
        }
    }

    // Permission launcher untuk GPS sebelum buka rute
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingRouteTujuan?.let { target ->
            launchGoogleMapsRoute(target)
            pendingRouteTujuan = null
        }
    }

    val handleBukaRute: (TujuanAntarJemput) -> Unit = { target ->
        onBukaRute(target)
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            launchGoogleMapsRoute(target)
        } else {
            pendingRouteTujuan = target
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LaunchedEffect(Unit) {
        if (tujuanList != null) {
            loadedTujuan = tujuanList
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        val jemputList = mutableListOf<TujuanAntarJemput>()
        val result = deliveryRepo.getDeliveries()
        result.onSuccess { delivs ->
            delivs.forEachIndexed { idx, d ->
                val items = d.orders.map { ord ->
                    val kodeStr = "ORD-${ord.id ?: d.id}"
                    val namaPaket = ord.packageName ?: "Paket #${ord.packageId ?: '-'}"
                    val infoPutih = if (ord.clothesAmount != null && ord.clothesAmount > 0) " (${ord.clothesAmount} putih)" else ""
                    PesananItem(kode = kodeStr, paket = "$namaPaket$infoPutih")
                }

                val alamatStr = d.address ?: "Alamat tidak tersedia"
                val patokanStr = if (alamatStr.contains("(Patokan:", ignoreCase = true)) {
                    val p = alamatStr.substringAfter("(Patokan:").substringBefore(")").trim()
                    "Patokan: $p"
                } else {
                    "Alamat: $alamatStr"
                }

                jemputList.add(
                    TujuanAntarJemput(
                        id = "J-${idx + 1}",
                        namaPelanggan = d.customerName ?: "Pelanggan #${d.customerId ?: d.id}",
                        jenis = JenisTugas.JEMPUT,
                        jarak = "Siap dijemput",
                        patokan = patokanStr,
                        deskripsi = d.description?.ifBlank { null },
                        pesanan = items,
                        latitude = d.latitude?.toDoubleOrNull(),
                        longitude = d.longitude?.toDoubleOrNull(),
                    )
                )
            }
        }

        val antarList = mutableListOf<TujuanAntarJemput>()
        try {
            val orderRepo = com.example.bpp_laundry.data.repository.OrderRepository()
            val orders = orderRepo.getOrders().getOrNull().orEmpty()
            val checkpoints = orderRepo.getOrderCheckpoints().getOrNull().orEmpty()
            val orderItems = orderRepo.getOrderItems().getOrNull().orEmpty()

            val latestCpByOrder = checkpoints.groupBy { it.orderId }.mapValues { (_, list) -> list.lastOrNull() }
            val itemsByOrder = orderItems.groupBy { it.orderId }

            val readyAntarOrders = orders.filter { o ->
                val cp = latestCpByOrder[o.id]
                val isSiapDiambil = cp?.checkpointId == 4 ||
                    (cp?.checkpointName?.contains("Siap Diambil", ignoreCase = true) == true)
                o.isDeliveryNeeded && isSiapDiambil
            }

            readyAntarOrders.forEachIndexed { idx, o ->
                val custId = o.customerId ?: 0
                val userId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
                val addrRow = try {
                    if (custId > 0) {
                        com.example.bpp_laundry.data.remote.RetrofitClient.instance
                            .getCustomerAddresses(userId, custId)
                            .body()?.data?.firstOrNull()
                    } else null
                } catch (_: Exception) { null }

                val addrStr = addrRow?.get("address")?.toString() ?: "Alamat tidak tersedia"
                val lat = (addrRow?.get("latitude") as? Number)?.toDouble()
                    ?: addrRow?.get("latitude")?.toString()?.toDoubleOrNull()
                val lng = (addrRow?.get("longitude") as? Number)?.toDouble()
                    ?: addrRow?.get("longitude")?.toString()?.toDoubleOrNull()

                val patokanStr = if (addrStr.contains("(Patokan:", ignoreCase = true)) {
                    "Patokan: " + addrStr.substringAfter("(Patokan:").substringBefore(")").trim()
                } else {
                    "Alamat: $addrStr"
                }

                val pesItems = itemsByOrder[o.id].orEmpty().map { it ->
                    val pkgName = it.packageName ?: "Laundry"
                    val qtyStr = if ((it.clothesAmount ?: 0) > 0 && (it.weightKg ?: 0.0) <= 0.0) {
                        "${it.clothesAmount} helai"
                    } else {
                        "${it.weightKg ?: 0.0} kg"
                    }
                    PesananItem(
                        kode = o.orderCode ?: "ORD-${o.id}",
                        paket = "$pkgName • $qtyStr"
                    )
                }

                antarList.add(
                    TujuanAntarJemput(
                        id = "A-${idx + 1}",
                        namaPelanggan = o.customerName ?: "Pelanggan",
                        jenis = JenisTugas.ANTAR,
                        jarak = "Siap diantar",
                        patokan = patokanStr,
                        pesanan = pesItems,
                        latitude = lat,
                        longitude = lng
                    )
                )
            }
        } catch (_: Exception) {
        }

        loadedTujuan = jemputList + antarList
        isLoading = false
    }

    val shuttlePrefs = remember {
        context.getSharedPreferences("bpp_laundry_shuttle_prefs", android.content.Context.MODE_PRIVATE)
    }
    var dismissedIds by remember {
        mutableStateOf(shuttlePrefs.getStringSet("dismissed_ids", emptySet())?.toSet() ?: emptySet())
    }
    val tujuan = (tujuanList ?: loadedTujuan).filterNot { it.id in dismissedIds }

    var filter by rememberSaveable { mutableStateOf(FilterTugas.SEMUA) }
    var expandedId by rememberSaveable(tujuan) { mutableStateOf(tujuan.firstOrNull()?.id) }

    val jumlahJemput = tujuan.count { it.jenis == JenisTugas.JEMPUT }
    val jumlahAntar = tujuan.count { it.jenis == JenisTugas.ANTAR }
    val tampil = when (filter) {
        FilterTugas.SEMUA -> tujuan
        FilterTugas.JEMPUT -> tujuan.filter { it.jenis == JenisTugas.JEMPUT }
        FilterTugas.ANTAR -> tujuan.filter { it.jenis == JenisTugas.ANTAR }
    }

    AppMainLayout(
        topBar = {
            TopBar(
                onBack = onBack,
                onSettingsClick = onSettingsClick,
            )
        },
        content = {
            // Filter baris
            FilterRow(
                selected = filter,
                counts = mapOf(
                    FilterTugas.SEMUA to tujuan.size,
                    FilterTugas.JEMPUT to jumlahJemput,
                    FilterTugas.ANTAR to jumlahAntar,
                ),
                onSelect = { filter = it },
            )

            // List Tujuan
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LF.Brand)
                }
            } else if (tampil.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Tidak ada tugas ${filter.label.lowercase()}",
                        style = inter(14, FontWeight.Normal, color = LF.TextSecondary)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tampil.forEach { item ->
                        TujuanCard(
                            tujuan = item,
                            expanded = expandedId == item.id,
                            onToggle = { expandedId = if (expandedId == item.id) null else item.id },
                            onBukaRute = { handleBukaRute(item) },
                            onBukaPesanan = { pesanan -> onBukaPesanan(item, pesanan) },
                            onTandaiSelesai = {
                                val updated = dismissedIds + item.id
                                dismissedIds = updated
                                shuttlePrefs.edit().putStringSet("dismissed_ids", updated).apply()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        },
        bottomBar = {}, // Tanpa bottom nav sesuai permintaan
        bottomBarHeight = 0.dp,
        horizontalPadding = 20.dp,
        verticalPadding = 16.dp,
        contentGap = 12.dp
    )
}

/* ------------------------------------------------------------------ */
/* Top bar                                                             */
/* ------------------------------------------------------------------ */

@Composable
private fun TopBar(
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Kembali ke pesanan",
                    tint = AppColors.TextMain,
                )
            }
            Text(
                text = "Antar Jemput",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextMain,
            )
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Pengaturan",
                tint = AppColors.TextMain,
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* Titik saat ini                                                      */
/* ------------------------------------------------------------------ */

@Composable
private fun TitikSaatIni(jumlahTujuan: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LF.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, LF.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(LF.BrandTint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.MyLocation,
                contentDescription = null,
                tint = LF.Brand,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Titik Saat Ini", style = inter(14, FontWeight.SemiBold))
            Text(
                "Jl. Melati No. 8 • $jumlahTujuan tujuan tersisa",
                style = inter(12, FontWeight.Normal, color = LF.TextSecondary),
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* Filter chips                                                        */
/* ------------------------------------------------------------------ */

@Composable
private fun FilterRow(
    selected: FilterTugas,
    counts: Map<FilterTugas, Int>,
    onSelect: (FilterTugas) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterTugas.entries.forEach { option ->
            val isSelected = option == selected
            val count = counts[option] ?: 0
            FilterChipItem(
                label = "${option.label} ($count)",
                selected = isSelected,
                onClick = { onSelect(option) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) LF.Brand else LF.Surface
    val textCol = if (selected) Color.White else LF.TextSecondary
    val borderModifier = if (selected) Modifier else Modifier.border(1.dp, LF.Border, RoundedCornerShape(14.dp))

    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(14.dp))
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = inter(13, FontWeight.Medium, color = textCol))
    }
}

/* ------------------------------------------------------------------ */
/* Kartu tujuan                                                        */
/* ------------------------------------------------------------------ */

@Composable
private fun TujuanCard(
    tujuan: TujuanAntarJemput,
    expanded: Boolean,
    onToggle: () -> Unit,
    onBukaRute: () -> Unit,
    onBukaPesanan: (PesananItem) -> Unit,
    onTandaiSelesai: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LF.Surface, RoundedCornerShape(16.dp))
            .border(1.dp, LF.Border, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Baris atas: avatar nomor urut + info pelanggan + badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(LF.BrandTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tujuan.id,
                    style = inter(15, FontWeight.Bold, color = LF.Brand),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(tujuan.namaPelanggan, style = inter(15, FontWeight.SemiBold))
                Text(
                    tujuan.jarak,
                    style = inter(12, FontWeight.Normal, color = LF.TextSecondary),
                )
            }
            BadgeTugas(tujuan.jenis)
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup" else "Buka",
                tint = LF.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (expanded) 180f else 0f),
            )
        }

        // Konten yang bisa dibuka/tutup
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Tombol Buka Rute & Tandai Selesai berdampingan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .background(LF.Brand, RoundedCornerShape(10.dp))
                            .clickable(onClick = onBukaRute),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Rute", style = inter(13, FontWeight.SemiBold, color = Color.White))
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .background(Color(0xFFDCFCE7), RoundedCornerShape(10.dp))
                            .clickable(onClick = onTandaiSelesai),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tandai Selesai", style = inter(13, FontWeight.SemiBold, color = Color(0xFF15803D)))
                    }
                }

                // Kotak patokan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LF.Background, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = LF.Brand,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        tujuan.patokan,
                        style = inter(12, FontWeight.Normal, lineHeight = 16, color = LF.TextSecondary),
                    )
                }

                // Kotak deskripsi (opsional)
                if (tujuan.deskripsi != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LF.Background, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = LF.Brand,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Text(
                            tujuan.deskripsi,
                            style = inter(12, FontWeight.Normal, lineHeight = 16, color = LF.TextSecondary),
                        )
                    }
                }

                // List pesanan langsung di bawah deskripsi
                tujuan.pesanan.forEach { pesanan ->
                    PesananRow(
                        pesanan = pesanan,
                        onClick = { onBukaPesanan(pesanan) },
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Item pesanan                                                        */
/* ------------------------------------------------------------------ */

@Composable
private fun PesananRow(
    pesanan: PesananItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LF.Surface, RoundedCornerShape(10.dp))
            .border(1.dp, LF.Border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(pesanan.paket, style = inter(13, FontWeight.SemiBold))
            Text(
                pesanan.kode,
                style = inter(12, FontWeight.Normal, color = LF.TextSecondary),
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(AppColors.PrimaryApp, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = "Tambah pesanan ${pesanan.kode}",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun BadgeTugas(jenis: JenisTugas) {
    val bg = if (jenis == JenisTugas.JEMPUT) LF.BrandTint else LF.ChipAntar
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(100.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(jenis.label, style = inter(11, FontWeight.Medium, lineHeight = 15, color = LF.Brand))
    }
}

/* ------------------------------------------------------------------ */
/* Preview                                                             */
/* ------------------------------------------------------------------ */

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AntarJemputScreenPreview() {
    AntarJemputScreen()
}