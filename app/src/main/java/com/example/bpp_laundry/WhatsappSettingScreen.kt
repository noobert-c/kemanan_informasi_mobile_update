package com.example.bpp_laundry

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bpp_laundry.data.model.WhatsAppConnectRequest
import com.example.bpp_laundry.data.model.WhatsAppSaveRequest
import com.example.bpp_laundry.data.model.WhatsAppSimulateRequest
import com.example.bpp_laundry.data.model.WhatsAppSettingsResponse
import com.example.bpp_laundry.data.model.WhatsAppSimulateResponse
import com.example.bpp_laundry.data.remote.RetrofitClient
import com.example.bpp_laundry.ui.layout.AppMainLayout
import com.example.bpp_laundry.ui.theme.AppColors
import kotlinx.coroutines.launch

@Composable
fun WhatsAppSettingsScreen(
    onBack: () -> Unit = {},
    onConnect: (token: String) -> Unit = {},
    onSave: (businessNumber: String, destinationNumber: String, specialInfo: String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val waPrefs = remember { context.getSharedPreferences("bpp_laundry_wa_prefs", android.content.Context.MODE_PRIVATE) }
    var reportDestinationNumber by remember {
        mutableStateOf(waPrefs.getString("report_destination_number", "") ?: "")
    }
    val scope = rememberCoroutineScope()
    val apiService = remember { RetrofitClient.instance }

    var businessNumber by rememberSaveable { mutableStateOf("") }
    var businessName by rememberSaveable { mutableStateOf("") }
    var deviceStatus by rememberSaveable { mutableStateOf("disconnect") }

    var token by rememberSaveable { mutableStateOf("") }
    var savedTokenMasked by rememberSaveable { mutableStateOf("") }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }

    var destinationNumber by rememberSaveable { mutableStateOf("") }
    var specialInfo by rememberSaveable { mutableStateOf("") }

    var isInitialLoading by remember { mutableStateOf(true) }
    var isConnecting by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    var connectFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var saveFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var simulateFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    // Ambil data pengaturan saat pertama kali layar dibuka
    LaunchedEffect(Unit) {
        isInitialLoading = true
        try {
            val response = apiService.getWhatsAppSettings(action = "check")
            if (response.isSuccessful && response.body()?.success == true) {
                val data = response.body()?.data
                if (data != null) {
                    val fetchedToken = data.token ?: ""
                    if (fetchedToken.contains("*")) {
                        savedTokenMasked = fetchedToken
                        token = ""
                    } else {
                        token = fetchedToken
                    }
                    businessNumber = data.businessNumber ?: ""
                    businessName = data.businessName ?: ""
                    deviceStatus = data.deviceStatus ?: "disconnect"
                    destinationNumber = data.destinationNumber ?: ""
                    specialInfo = data.specialInfo ?: ""
                }
            }
        } catch (_: Exception) {
            // Offline/fallback
        } finally {
            isInitialLoading = false
        }
    }

    AppMainLayout(
        horizontalPadding = 20.dp,
        verticalPadding = 16.dp,
        contentGap = 20.dp,
        bottomBarHeight = 0.dp,
        topBar = {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = "Kembali",
                        tint = AppColors.TextMain
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Pengaturan WhatsApp",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.TextMain
                )
            }
        },
        content = {
            if (isInitialLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppColors.PrimaryApp)
                }
            } else {
                // 1. INFORMASI KONTAK WHATSAPP BISNIS (DARI FONNTE)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Nomor WhatsApp Bisnis",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.TextMain
                        )

                        val isConnected = deviceStatus.equals("connect", ignoreCase = true)
                        Icon(
                            imageVector = if (isConnected) Icons.Outlined.Verified else Icons.Outlined.Info,
                            contentDescription = if (isConnected) "Terhubung" else "Belum Terhubung",
                            tint = if (isConnected) AppColors.PrimaryApp else Color(0xFFE11D48),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.Surface,
                        border = BorderStroke(
                            1.dp,
                            if (deviceStatus.equals("connect", ignoreCase = true)) AppColors.BorderApp else Color(0xFFFECDD3)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (deviceStatus.equals("connect", ignoreCase = true))
                                            AppColors.PrimaryApp.copy(alpha = 0.10f)
                                        else
                                            Color(0xFFFFE4E6)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "WA",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (deviceStatus.equals("connect", ignoreCase = true)) AppColors.PrimaryApp else Color(0xFFE11D48)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val displayedNumber = if (businessNumber.isNotBlank()) businessNumber else "(Belum tersambung)"
                                Text(
                                    text = displayedNumber,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AppColors.TextMain
                                )

                                val statusLabel = if (deviceStatus.equals("connect", ignoreCase = true)) {
                                    val nameSuffix = if (businessName.isNotBlank()) " · $businessName" else ""
                                    "Terhubung ke Fonnte$nameSuffix"
                                } else {
                                    "Belum terhubung ke Fonnte"
                                }
                                Text(
                                    text = statusLabel,
                                    fontSize = 12.sp,
                                    color = if (deviceStatus.equals("connect", ignoreCase = true)) Color(0xFF059669) else Color(0xFFE11D48)
                                )
                            }

                            Icon(
                                imageVector = if (deviceStatus.equals("connect", ignoreCase = true)) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (deviceStatus.equals("connect", ignoreCase = true)) AppColors.PrimaryApp else Color(0xFFE11D48),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // 2. INPUT TOKEN FONNTE
                    Text(
                        text = "Token WhatsApp (Fonnte)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.TextMain
                    )

                    OutlinedTextField(
                        value = token,
                        onValueChange = {
                            token = it
                            connectFeedback = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = if (savedTokenMasked.isNotBlank()) {
                                    "Tersimpan ($savedTokenMasked) - isi untuk ganti"
                                } else {
                                    "Masukkan API token Fonnte"
                                },
                                fontSize = 12.sp,
                                color = AppColors.TextSecondary
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false
                        ),
                        trailingIcon = {
                            IconButton(onClick = { tokenVisible = !tokenVisible }) {
                                Icon(
                                    imageVector = if (tokenVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (tokenVisible) "Sembunyikan token" else "Tampilkan token",
                                    tint = AppColors.TextSecondary
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.PrimaryApp,
                            unfocusedBorderColor = AppColors.BorderApp,
                            focusedTextColor = AppColors.TextMain,
                            unfocusedTextColor = AppColors.TextMain,
                            cursorColor = AppColors.PrimaryApp,
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface
                        )
                    )

                    // TOMBOL SAMBUNGKAN
                    Button(
                        onClick = {
                            if (token.isBlank()) {
                                Toast.makeText(context, "Silakan masukkan token Fonnte terlebih dahulu", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            onConnect(token.trim())
                            isConnecting = true
                            connectFeedback = null
                            scope.launch {
                                try {
                                    val res = apiService.connectWhatsApp(WhatsAppConnectRequest(token = token.trim()))
                                    if (res.isSuccessful && res.body()?.success == true) {
                                        val d = res.body()?.data
                                        deviceStatus = d?.deviceStatus ?: "connect"
                                        businessNumber = d?.businessNumber ?: businessNumber
                                        businessName = d?.businessName ?: businessName
                                        connectFeedback = Pair(true, res.body()?.message ?: "WhatsApp berhasil terhubung!")
                                    } else {
                                        val d = res.body()?.data
                                        if (d != null) {
                                            deviceStatus = d.deviceStatus ?: "disconnect"
                                            businessNumber = d.businessNumber ?: businessNumber
                                        }
                                        connectFeedback = Pair(false, res.body()?.message ?: "Gagal menyambungkan ke Fonnte.")
                                    }
                                } catch (e: Exception) {
                                    connectFeedback = Pair(false, "Terjadi kesalahan koneksi: ${e.message}")
                                } finally {
                                    isConnecting = false
                                }
                            }
                        },
                        enabled = token.isNotBlank() && !isConnecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.PrimaryApp,
                            contentColor = Color.White
                        )
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sambungkan",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    connectFeedback?.let { (success, msg) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (success) AppColors.PrimaryApp else Color(0xFFE11D48),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = msg,
                                fontSize = 13.sp,
                                color = if (success) AppColors.PrimaryApp else Color(0xFFE11D48)
                            )
                        }
                    }
                }

                // 3. NOMOR TUJUAN (UNTUK SIMULASI)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nomor Tujuan (Target Simulasi)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.TextMain
                    )

                    OutlinedTextField(
                        value = destinationNumber,
                        onValueChange = {
                            destinationNumber = it.filter { char -> char.isDigit() || char == '+' }
                            saveFeedback = null
                            simulateFeedback = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Nomor tujuan untuk simulasi kirim pesan",
                                fontSize = 12.sp,
                                color = AppColors.TextSecondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.PrimaryApp,
                            unfocusedBorderColor = AppColors.BorderApp,
                            focusedTextColor = AppColors.TextMain,
                            unfocusedTextColor = AppColors.TextMain,
                            cursorColor = AppColors.PrimaryApp,
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface
                        )
                    )

                    Text(
                        text = "Gunakan kode negara, contoh: 6281234567890.",
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary
                    )
                }

                // 3b. NOMOR TUJUAN LAPORAN PDF
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nomor Tujuan Laporan PDF",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.TextMain
                    )

                    OutlinedTextField(
                        value = reportDestinationNumber,
                        onValueChange = {
                            val filtered = it.filter { char -> char.isDigit() || char == '+' }
                            reportDestinationNumber = filtered
                            waPrefs.edit().putString("report_destination_number", filtered).apply()
                            saveFeedback = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Nomor WA tujuan pengiriman file PDF laporan",
                                fontSize = 12.sp,
                                color = AppColors.TextSecondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.PrimaryApp,
                            unfocusedBorderColor = AppColors.BorderApp,
                            focusedTextColor = AppColors.TextMain,
                            unfocusedTextColor = AppColors.TextMain,
                            cursorColor = AppColors.PrimaryApp,
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface
                        )
                    )

                    Text(
                        text = "File PDF laporan yang selesai dibuat akan dikirimkan ke nomor WhatsApp ini.",
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary
                    )
                }

                // 4. INFORMASI KHUSUS (MENGGANTIKAN TEMPLATE PESAN)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Informasi Khusus",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.TextMain
                    )

                    OutlinedTextField(
                        value = specialInfo,
                        onValueChange = {
                            specialInfo = it
                            saveFeedback = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 120.dp),
                        placeholder = {
                            Text(
                                text = "Informasi tambahan yang mau diikutkan saat pesan dikirim ke pelanggan (opsional / default kosong)...",
                                fontSize = 13.sp,
                                color = AppColors.TextSecondary
                            )
                        },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.PrimaryApp,
                            unfocusedBorderColor = AppColors.BorderApp,
                            focusedTextColor = AppColors.TextMain,
                            unfocusedTextColor = AppColors.TextMain,
                            cursorColor = AppColors.PrimaryApp,
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface
                        )
                    )

                    Text(
                        text = "Informasi ini otomatis disisipkan di bagian bawah pesan notifikasi pelanggan.",
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary
                    )
                }

                // 5. TOMBOL SIMULASIKAN PESAN (DI ATAS SIMPAN PENGATURAN)
                OutlinedButton(
                    onClick = {
                        if (destinationNumber.isBlank()) {
                            Toast.makeText(context, "Isi nomor tujuan terlebih dahulu untuk simulasi", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        if (token.isBlank() && savedTokenMasked.isBlank()) {
                            Toast.makeText(context, "Token WhatsApp belum diisi", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        isSimulating = true
                        simulateFeedback = null
                        scope.launch {
                            try {
                                val res = apiService.simulateWhatsApp(
                                    WhatsAppSimulateRequest(
                                        token = token.trim(),
                                        destinationNumber = destinationNumber.trim(),
                                        specialInfo = specialInfo.trim()
                                    )
                                )
                                if (res.isSuccessful && res.body()?.success == true) {
                                    simulateFeedback = Pair(true, res.body()?.message ?: "Pesan simulasi berhasil dikirim!")
                                } else {
                                    simulateFeedback = Pair(false, res.body()?.message ?: "Gagal mengirim simulasi pesan")
                                }
                            } catch (e: Exception) {
                                simulateFeedback = Pair(false, "Kesalahan: ${e.message}")
                            } finally {
                                isSimulating = false
                            }
                        }
                    },
                    enabled = destinationNumber.isNotBlank() && !isSimulating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AppColors.PrimaryApp
                    ),
                    border = BorderStroke(1.dp, AppColors.PrimaryApp)
                ) {
                    if (isSimulating) {
                        CircularProgressIndicator(color = AppColors.PrimaryApp, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Simulasikan Pesan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                simulateFeedback?.let { (success, msg) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                            contentDescription = null,
                            tint = if (success) AppColors.PrimaryApp else Color(0xFFE11D48),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            color = if (success) AppColors.PrimaryApp else Color(0xFFE11D48)
                        )
                    }
                }

                // 6. TOMBOL SIMPAN PENGATURAN
                Button(
                    onClick = {
                        onSave(businessNumber, destinationNumber.trim(), specialInfo.trim())
                        isSaving = true
                        saveFeedback = null
                        scope.launch {
                            try {
                                val res = apiService.saveWhatsAppSettings(
                                    WhatsAppSaveRequest(
                                        token = token.trim(),
                                        destinationNumber = destinationNumber.trim(),
                                        specialInfo = specialInfo.trim()
                                    )
                                )
                                if (res.isSuccessful && res.body()?.success == true) {
                                    saveFeedback = Pair(true, "Pengaturan WhatsApp berhasil disimpan")
                                } else {
                                    saveFeedback = Pair(false, res.body()?.message ?: "Gagal menyimpan pengaturan")
                                }
                            } catch (e: Exception) {
                                saveFeedback = Pair(false, "Kesalahan: ${e.message}")
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.PrimaryApp,
                        contentColor = Color.White
                    )
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Simpan Pengaturan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                saveFeedback?.let { (success, msg) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                            contentDescription = null,
                            tint = if (success) AppColors.PrimaryApp else Color(0xFFE11D48),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            color = if (success) AppColors.PrimaryApp else Color(0xFFE11D48)
                        )
                    }
                }
            }
        },
        bottomBar = {}
    )
}

@Preview(showBackground = true)
@Composable
private fun WhatsAppSettingsPreview() {
    WhatsAppSettingsScreen()
}
