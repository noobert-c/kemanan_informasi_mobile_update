package com.example.bpp_laundry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
    val deliveryRepo = remember { DeliveryRepository() }
    var loadedTujuan by remember { mutableStateOf<List<TujuanAntarJemput>>(emptyList()) }
    var isLoading by remember { mutableStateOf(tujuanList == null) }

    LaunchedEffect(Unit) {
        if (tujuanList != null) {
            loadedTujuan = tujuanList
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        val result = deliveryRepo.getDeliveries()
        result.onSuccess { delivs ->
            val mapped = delivs.mapIndexed { idx, d ->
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

                TujuanAntarJemput(
                    id = (idx + 1).toString(),
                    namaPelanggan = d.customerName ?: "Pelanggan #${d.customerId ?: d.id}",
                    jenis = JenisTugas.JEMPUT,
                    jarak = "Siap dijemput",
                    patokan = patokanStr,
                    deskripsi = d.description?.ifBlank { null },
                    pesanan = items
                )
            }
            loadedTujuan = mapped
            isLoading = false
        }.onFailure {
            isLoading = false
        }
    }

    val tujuan = tujuanList ?: loadedTujuan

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
            // Titik Saat ini
            TitikSaatIni(jumlahTujuan = tujuan.size)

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
                            onBukaRute = { onBukaRute(item) },
                            onBukaPesanan = { pesanan -> onBukaPesanan(item, pesanan) },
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
                // Tombol Buka Rute (fill width) tepat di atas patokan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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