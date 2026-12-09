package com.example.bpp_laundry

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bpp_laundry.data.model.CustomerResponse
import com.example.bpp_laundry.data.model.PackageResponse
import com.example.bpp_laundry.order.AddOrderUiState
import com.example.bpp_laundry.order.AddOrderViewModel
import com.example.bpp_laundry.ui.components.AppTopSpacer
import java.util.Locale

/* -------------------------------------------------------------------------- */
/*  Tema & parameter layout                                                   */
/* -------------------------------------------------------------------------- */

private object AddOrderColors {
    val Primary = Color(0xFF0F766E)
    val OnPrimary = Color.White
    val Background = Color(0xFFF8FAFC)
    val Surface = Color.White
    val Border = Color(0xFFE2E8F0)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
    val Danger = Color(0xFFEF4444)
}

private object AddOrderLayout {
    val HorizontalPadding = 24.dp
    val VerticalPadding = 16.dp
    val ContentGap = 16.dp
    val TopBarHeight = 54.dp
    val TopBarElevation = 8.dp
    const val TopBarShadowAlpha = 0.10f
    val BottomBarHeight = 104.dp
    val BottomBarOffset = 0.dp
    val BottomBarPadding = 0.dp
    val ContentMaxWidth = 560.dp
    val DialogMaxWidth = 342.dp
}

private val Inter: FontFamily = FontFamily.Default
private val FieldShape = RoundedCornerShape(12.dp)
private val CardShape = RoundedCornerShape(16.dp)

private fun inter(
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    color: Color = AddOrderColors.Text,
    lineHeight: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    color = color,
)

private val InputTextStyle = inter(14.sp)

private fun formatRupiah(value: Long): String =
    "Rp " + String.format(Locale.forLanguageTag("id-ID"), "%,d", value)

/** Hanya angka + satu pemisah desimal, maksimal 2 digit desimal. */
private fun sanitizeWeight(input: String): String {
    val cleaned = input.filter { it.isDigit() || it == ',' || it == '.' }
    val sepIndex = cleaned.indexOfFirst { it == ',' || it == '.' }
    if (sepIndex == -1) return cleaned.take(4)
    val intPart = cleaned.substring(0, sepIndex).take(4)
    val decPart = cleaned.substring(sepIndex + 1).filter { it.isDigit() }.take(2)
    return "$intPart,$decPart"
}

/* -------------------------------------------------------------------------- */
/*  Entry Screen yang terhubung ke ViewModel                                  */
/* -------------------------------------------------------------------------- */

@Composable
fun AddOrderScreen(
    viewModel: AddOrderViewModel = viewModel(),
    prefill: com.example.bpp_laundry.order.OrderPrefill? = null,
    onExit: () -> Unit = {},
    onSaved: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var activeQrPayment by remember { mutableStateOf<PaymentQrUiState?>(null) }
    var showCashConfirmDialog by remember { mutableStateOf(false) }
    var isTest1k by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.resetForm()
        if (prefill != null) {
            viewModel.applyPrefill(prefill)
        }
        viewModel.refreshPackages()
    }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    // Jika sedang di halaman QR Payment
    if (activeQrPayment != null) {
        PaymentQrScreen(
            state = activeQrPayment!!,
            onBackClick = { activeQrPayment = null },
            onPaymentConfirmed = {
                viewModel.saveOrder(onSaved = {
                    activeQrPayment = null
                    onSaved()
                })
            }
        )
    } else {
        AddOrderScreenContent(
            state = state,
            onCustomerQueryChange = viewModel::onCustomerQueryChange,
            onCustomerSelected = viewModel::onCustomerSelected,
            onPackageSelected = viewModel::onPackageSelected,
            onWeightChange = viewModel::onWeightChange,
            onClothesAmountChange = viewModel::onClothesAmountChange,
            onWhiteClothesToggle = viewModel::onWhiteClothesToggle,
            onBayarSekarangToggle = viewModel::onBayarSekarangToggle,
            onDeliveryToggle = viewModel::onDeliveryToggle,
            onPaymentSelected = viewModel::onPaymentSelected,
            isTest1k = isTest1k,
            onTest1kToggle = { isTest1k = it },
            onSaveClick = {
                if (state.selectedPayment == "QRIS") {
                    val weightText = if (state.weightValue != null && state.weightValue!! > 0) {
                        val w = state.weightValue!!
                        if (w % 1.0 == 0.0) "${w.toLong()} kg" else "$w kg".replace('.', ',')
                    } else null
                    val clothesText = if (state.isWhiteClothes && state.clothesAmountValue != null && state.clothesAmountValue!! > 0) {
                        "${state.clothesAmountValue} helai"
                    } else null

                    activeQrPayment = PaymentQrUiState(
                        amount = formatRupiah(state.total),
                        packageType = state.selectedPackage?.name ?: "-",
                        weight = weightText,
                        clothesAmount = clothesText,
                        customerName = state.selectedCustomer?.name ?: state.customerQuery.ifBlank { "Pelanggan" },
                        qrSeed = "QR-" + System.currentTimeMillis().toString().takeLast(6)
                    )
                } else {
                    // Tunai -> Tampilkan pop up konfirmasi
                    showCashConfirmDialog = true
                }
            },
            onExit = onExit,
        )

        if (showCashConfirmDialog) {
            val weightText = if (state.weightValue != null && state.weightValue!! > 0) {
                val w = state.weightValue!!
                if (w % 1.0 == 0.0) "${w.toLong()} kg" else "$w kg".replace('.', ',')
            } else null
            val clothesText = if (state.isWhiteClothes && state.clothesAmountValue != null && state.clothesAmountValue!! > 0) {
                "${state.clothesAmountValue} helai"
            } else null

            CashConfirmationDialog(
                customerName = state.selectedCustomer?.name ?: state.customerQuery.ifBlank { "Pelanggan" },
                packageName = state.selectedPackage?.name ?: "-",
                weight = weightText,
                clothesAmount = clothesText,
                totalAmount = formatRupiah(if (isTest1k) 1000L else state.total),
                onDismiss = { showCashConfirmDialog = false },
                onConfirm = {
                    showCashConfirmDialog = false
                    viewModel.saveOrder(onSaved = onSaved)
                }
            )
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Komponen Layar Utama                                                      */
/* -------------------------------------------------------------------------- */

@Composable
fun AddOrderScreenContent(
    state: AddOrderUiState = AddOrderUiState(),
    isTest1k: Boolean = false,
    onTest1kToggle: (Boolean) -> Unit = {},
    onCustomerQueryChange: (String) -> Unit = {},
    onCustomerSelected: (CustomerResponse) -> Unit = {},
    onPackageSelected: (PackageResponse) -> Unit = {},
    onWeightChange: (String) -> Unit = {},
    onClothesAmountChange: (String) -> Unit = {},
    onWhiteClothesToggle: (Boolean) -> Unit = {},
    onBayarSekarangToggle: (Boolean) -> Unit = {},
    onDeliveryToggle: (Boolean) -> Unit = {},
    onPaymentSelected: (String) -> Unit = {},
    onSaveClick: () -> Unit = {},
    onExit: () -> Unit = {},
) {
    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    fun requestExit() {
        if (state.isDirty) showExitDialog = true else onExit()
    }
    BackHandler(onBack = ::requestExit)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AddOrderColors.Background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = AddOrderLayout.ContentMaxWidth)
                .fillMaxSize(),
        ) {
            TopBar(
                title = "Tambah Pesanan",
                onBack = ::requestExit,
            )

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(
                        start = AddOrderLayout.HorizontalPadding,
                        end = AddOrderLayout.HorizontalPadding,
                        top = AddOrderLayout.VerticalPadding,
                        bottom = AddOrderLayout.VerticalPadding +
                                AddOrderLayout.BottomBarHeight +
                                navBarBottom,
                    ),
                verticalArrangement = Arrangement.spacedBy(AddOrderLayout.ContentGap),
            ) {
                OrderForm(
                    state = state,
                    onCustomerQueryChange = onCustomerQueryChange,
                    onCustomerSelected = onCustomerSelected,
                    onPackageSelected = onPackageSelected,
                    onWeightChange = onWeightChange,
                    onClothesAmountChange = onClothesAmountChange,
                    onWhiteClothesToggle = onWhiteClothesToggle,
                    onBayarSekarangToggle = onBayarSekarangToggle,
                    onDeliveryToggle = onDeliveryToggle,
                    onPaymentSelected = onPaymentSelected,
                    isTest1k = isTest1k,
                    onTest1kToggle = onTest1kToggle,
                )
            }
        }

        // Bottom bar mengambang di atas konten
        BottomBar(
            enabled = state.canSave,
            isSubmitting = state.isSubmitting,
            onSaveClick = onSaveClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showExitDialog) {
        ExitConfirmationDialog(
            onDismiss = { showExitDialog = false },
            onConfirm = {
                showExitDialog = false
                onExit()
            },
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Top bar & bottom bar                                                      */
/* -------------------------------------------------------------------------- */

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(1f)
            .shadow(
                elevation = AddOrderLayout.TopBarElevation,
                ambientColor = AddOrderColors.Text.copy(alpha = AddOrderLayout.TopBarShadowAlpha),
                spotColor = AddOrderColors.Text.copy(alpha = AddOrderLayout.TopBarShadowAlpha),
            )
            .background(AddOrderColors.Surface)
            .statusBarsPadding(),
    ) {
        AppTopSpacer()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AddOrderLayout.TopBarHeight)
                .padding(horizontal = AddOrderLayout.HorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AddOrderColors.Surface)
                    .border(1.dp, AddOrderColors.Border, CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Kembali",
                    tint = AddOrderColors.Text,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(text = title, style = inter(24.sp, FontWeight.SemiBold))
        }
    }
}

@Composable
private fun BottomBar(
    enabled: Boolean,
    isSubmitting: Boolean,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = AddOrderLayout.ContentMaxWidth)
            .navigationBarsPadding()
            .offset(y = -AddOrderLayout.BottomBarOffset)
            .padding(AddOrderLayout.BottomBarPadding)
            .padding(horizontal = AddOrderLayout.HorizontalPadding)
            .height(AddOrderLayout.BottomBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        SaveButton(
            text = if (isSubmitting) "Menyimpan Pesanan..." else "Simpan Pesanan",
            enabled = enabled && !isSubmitting,
            isLoading = isSubmitting,
            onClick = onSaveClick,
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Isi formulir                                                              */
/* -------------------------------------------------------------------------- */

@Composable
private fun OrderForm(
    state: AddOrderUiState,
    onCustomerQueryChange: (String) -> Unit,
    onCustomerSelected: (CustomerResponse) -> Unit,
    onPackageSelected: (PackageResponse) -> Unit,
    onWeightChange: (String) -> Unit,
    onClothesAmountChange: (String) -> Unit,
    onWhiteClothesToggle: (Boolean) -> Unit,
    onBayarSekarangToggle: (Boolean) -> Unit,
    onDeliveryToggle: (Boolean) -> Unit,
    onPaymentSelected: (String) -> Unit,
    isTest1k: Boolean = false,
    onTest1kToggle: (Boolean) -> Unit = {},
) {
    // 1. Pelanggan (Input Search dengan Dropdown Suggestion persis seperti Jenis Layanan)
    CustomerSearchField(
        query = state.customerQuery,
        selectedCustomer = state.selectedCustomer,
        customers = state.customers,
        onQueryChange = onCustomerQueryChange,
        onSelected = onCustomerSelected,
    )

    // 2. Paket Layanan (diambil dari database)
    SelectField(
        label = "Jenis Layanan / Paket",
        placeholder = if (state.isLoadingPackages) "Memuat paket..." else "Pilih jenis layanan",
        selectedText = state.selectedPackage?.name,
        options = state.packages,
        optionLabel = { pkg ->
            val kgStr = if (pkg.pricePerKg != null && pkg.pricePerKg > 0) "${formatRupiah(pkg.pricePerKg.toLong())}/kg" else null
            val clothesStr = if (pkg.pricePerClothes != null && pkg.pricePerClothes > 0) "${formatRupiah(pkg.pricePerClothes.toLong())}/helai" else null
            val prices = listOfNotNull(kgStr, clothesStr).joinToString(" • ")
            if (prices.isNotEmpty()) "${pkg.name} • $prices" else pkg.name
        },
        onSelected = onPackageSelected,
    )

    // Checkbox Pakaian Putih di atas row Berat Cucian
    OptionRow(
        label = "Pakaian Putih",
        description = "Pemisahan cucian khusus pakaian putih",
        checked = state.isWhiteClothes,
        onCheckedChange = onWhiteClothesToggle,
    )

    // 3. Input Harga per Kg (Opsi 1)
    TwoColumnRow {
        TextInputField(
            label = "Berat Cucian (kg)",
            value = if (!state.isWhiteClothes) state.weight else "",
            onValueChange = { onWeightChange(sanitizeWeight(it)) },
            placeholder = if (!state.isWhiteClothes) "0" else "Nonaktif (mode helai aktif)",
            keyboardType = KeyboardType.Decimal,
            enabled = !state.isWhiteClothes,
            modifier = Modifier.weight(1f),
        )
        TextInputField(
            label = "Tarif per Kg",
            value = if (!state.isWhiteClothes && state.selectedPackage?.pricePerKg != null && state.selectedPackage.pricePerKg > 0) {
                formatRupiah(state.selectedPackage.pricePerKg.toLong())
            } else "-",
            onValueChange = {},
            placeholder = "-",
            keyboardType = KeyboardType.Number,
            readOnly = true,
            enabled = !state.isWhiteClothes,
            modifier = Modifier.weight(1f),
        )
    }

    // 4. Input Harga per Helai / Satuan (Opsi 2)
    TwoColumnRow {
        TextInputField(
            label = "Jumlah Pakaian (helai)",
            value = if (state.isWhiteClothes) state.clothesAmount else "",
            onValueChange = onClothesAmountChange,
            placeholder = if (state.isWhiteClothes) "0" else "Centang pakaian putih",
            keyboardType = KeyboardType.Number,
            enabled = state.isWhiteClothes,
            modifier = Modifier.weight(1f),
        )
        TextInputField(
            label = "Tarif per Helai",
            value = if (state.isWhiteClothes && state.selectedPackage?.pricePerClothes != null && state.selectedPackage.pricePerClothes > 0) {
                formatRupiah(state.selectedPackage.pricePerClothes.toLong())
            } else "-",
            onValueChange = {},
            placeholder = "-",
            keyboardType = KeyboardType.Number,
            readOnly = true,
            enabled = state.isWhiteClothes,
            modifier = Modifier.weight(1f),
        )
    }

    // 5. Opsi Tambahan (Bayar Sekarang)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OptionRow(
            label = "Bayar Sekarang",
            description = "Tandai pesanan lunas saat dibuat",
            checked = state.isBayarSekarang,
            onCheckedChange = onBayarSekarangToggle,
        )
    }

    // 6. Metode Pembayaran
    SelectField(
        label = "Metode Pembayaran",
        placeholder = if (state.isBayarSekarang) "Pilih metode pembayaran" else "Aktifkan Bayar Sekarang",
        selectedText = if (state.isBayarSekarang) state.selectedPayment else null,
        options = state.paymentMethods,
        optionLabel = { it },
        onSelected = onPaymentSelected,
        enabled = state.isBayarSekarang,
    )

    // 7. Ringkasan Total
    TotalSummary(
        weight = state.weightValue,
        rateKg = state.rateKg,
        clothes = state.clothesAmountValue,
        rateClothes = state.rateClothes,
        total = if (isTest1k) 1000L else state.total,
    )
}

@Composable
private fun TwoColumnRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AddOrderLayout.ContentGap),
        content = content,
    )
}



@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AddOrderColors.Border),
    )
}

/* -------------------------------------------------------------------------- */
/*  Komponen field                                                            */
/* -------------------------------------------------------------------------- */

@Composable
private fun FieldLabel(text: String) {
    Text(text = text, style = inter(13.sp, FontWeight.Medium, lineHeight = 19.sp))
}

@Composable
private fun Placeholder(text: String) {
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = inter(14.sp, color = AddOrderColors.Muted),
    )
}

@Composable
private fun FieldContainer(
    focused: Boolean = false,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(FieldShape)
            .background(if (enabled) AddOrderColors.Surface else Color(0xFFF1F5F9))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) AddOrderColors.Primary else AddOrderColors.Border,
                shape = FieldShape,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun RowScope.ValueOrPlaceholder(value: String?, placeholder: String) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (value.isNullOrEmpty()) {
            Placeholder(placeholder)
        } else {
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = InputTextStyle,
            )
        }
    }
}

@Composable
private fun TextInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    readOnly: Boolean = false,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.6f),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FieldLabel(label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly || !enabled,
            enabled = enabled && !readOnly,
            singleLine = true,
            textStyle = InputTextStyle,
            cursorBrush = SolidColor(AddOrderColors.Primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                FieldContainer(
                    focused = focused && enabled && !readOnly,
                    enabled = enabled
                ) {
                    if (prefix != null) {
                        Text(text = prefix, style = inter(14.sp, FontWeight.Medium, AddOrderColors.Muted))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Placeholder(placeholder)
                        inner()
                    }
                }
            },
        )
    }
}

@Composable
private fun CustomerSearchField(
    query: String,
    selectedCustomer: CustomerResponse?,
    customers: List<CustomerResponse>,
    onQueryChange: (String) -> Unit,
    onSelected: (CustomerResponse) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val fieldWidth: Dp = with(LocalDensity.current) { fieldWidthPx.toDp() }

    val filteredCustomers = remember(customers, query) {
        if (query.isBlank()) {
            customers
        } else {
            customers.filter {
                it.name.contains(query, ignoreCase = true) ||
                (!it.phone.isNullOrBlank() && it.phone.contains(query))
            }
        }
    }

    val showDropdown = expanded && filteredCustomers.isNotEmpty() && selectedCustomer == null

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel("Nama Pelanggan")
        Box {
            Box(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { fieldWidthPx = it.width }
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = {
                        onQueryChange(it)
                        expanded = true
                    },
                    singleLine = true,
                    textStyle = InputTextStyle,
                    cursorBrush = SolidColor(AddOrderColors.Primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            focused = it.isFocused
                            if (it.isFocused && selectedCustomer == null) {
                                expanded = true
                            }
                        },
                    decorationBox = { inner ->
                        FieldContainer(focused = focused) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = AddOrderColors.Muted,
                                modifier = Modifier.size(20.dp),
                            )
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Placeholder("Cari atau ketik nama pelanggan")
                                inner()
                            }
                            if (selectedCustomer != null) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Pelanggan dipilih",
                                    tint = AddOrderColors.Primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                )
            }

            DropdownMenu(
                expanded = showDropdown,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = false),
                modifier = Modifier
                    .width(fieldWidth)
                    .background(AddOrderColors.Surface),
            ) {
                filteredCustomers.forEach { customer ->
                    val label = if (!customer.phone.isNullOrBlank()) {
                        "${customer.name} • ${customer.phone}"
                    } else {
                        customer.name
                    }
                    DropdownMenuItem(
                        text = { Text(text = label, style = InputTextStyle) },
                        onClick = {
                            onSelected(customer)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> SelectField(
    label: String,
    placeholder: String,
    selectedText: String?,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val fieldWidth: Dp = with(LocalDensity.current) { fieldWidthPx.toDp() }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Box {
            Box(
                Modifier
                    .onSizeChanged { fieldWidthPx = it.width }
                    .clickable(enabled = enabled, role = Role.DropdownList) { expanded = true },
            ) {
                FieldContainer(focused = expanded && enabled, enabled = enabled) {
                    ValueOrPlaceholder(selectedText, placeholder)
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = AddOrderColors.Muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .width(fieldWidth)
                    .background(AddOrderColors.Surface),
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text = optionLabel(option), style = InputTextStyle) },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        },
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Checkbox opsi                                                             */
/* -------------------------------------------------------------------------- */

@Composable
private fun OptionRow(
    label: String,
    description: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val boxShape = RoundedCornerShape(6.dp)
    val boxColor = if (!enabled) Color(0xFFE5E7EB) else if (checked) AddOrderColors.Primary else AddOrderColors.Surface
    val borderColor = if (!enabled) Color(0xFFD1D5DB) else if (checked) AddOrderColors.Primary else AddOrderColors.Border

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = onCheckedChange,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(boxShape)
                .background(boxColor)
                .border(1.dp, borderColor, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = AddOrderColors.OnPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = label, style = inter(14.sp, FontWeight.Medium))
            description?.let {
                Text(text = it, style = inter(12.sp, color = AddOrderColors.Muted))
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Ringkasan total                                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun TotalSummary(
    weight: Double?,
    rateKg: Long,
    clothes: Int?,
    rateClothes: Long,
    total: Long
) {
    val parts = mutableListOf<String>()
    if (weight != null && weight > 0.0 && rateKg > 0L) {
        val weightText = if (weight % 1.0 == 0.0) weight.toLong().toString()
        else weight.toString().replace('.', ',')
        parts.add("$weightText kg × ${formatRupiah(rateKg)}")
    }
    if (clothes != null && clothes > 0 && rateClothes > 0L) {
        parts.add("$clothes helai × ${formatRupiah(rateClothes)}")
    }

    val breakdown = if (parts.isNotEmpty()) {
        parts.joinToString(" + ")
    } else {
        "Isi berat atau jumlah pakaian untuk melihat total"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AddOrderColors.Surface)
            .border(1.dp, AddOrderColors.Border, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = "Total Biaya", style = inter(12.sp, FontWeight.Medium, AddOrderColors.Muted))
        Text(text = formatRupiah(total), style = inter(22.sp, FontWeight.Bold, AddOrderColors.Primary))
        Text(text = breakdown, style = inter(12.sp, color = AddOrderColors.Muted))
    }
}

/** Tombol simpan */
@Composable
private fun SaveButton(
    text: String,
    enabled: Boolean,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(FieldShape)
            .background(AddOrderColors.Primary)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = AddOrderColors.OnPrimary,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(text = text, style = inter(16.sp, FontWeight.SemiBold, AddOrderColors.OnPrimary))
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Dialog konfirmasi keluar                                                  */
/* -------------------------------------------------------------------------- */

@Composable
private fun ExitConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { dialogWindow?.setDimAmount(0.4f) }

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = AddOrderLayout.DialogMaxWidth)
                .fillMaxWidth()
                .clip(CardShape)
                .background(AddOrderColors.Surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Keluar dari halaman ini?",
                    textAlign = TextAlign.Center,
                    style = inter(18.sp, FontWeight.SemiBold),
                )
                Text(
                    text = "Data pesanan yang sudah diisi belum disimpan dan akan hilang.",
                    textAlign = TextAlign.Center,
                    style = inter(14.sp, color = AddOrderColors.Muted, lineHeight = 20.sp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogButton("Batal", primary = false, onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogButton("Ya, Keluar", primary = true, onClick = onConfirm, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(FieldShape)
            .background(if (primary) AddOrderColors.Primary else AddOrderColors.Surface)
            .then(if (primary) Modifier else Modifier.border(1.5.dp, AddOrderColors.Primary, FieldShape))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            maxLines = 1,
            style = inter(
                16.sp,
                FontWeight.Medium,
                if (primary) AddOrderColors.OnPrimary else AddOrderColors.Primary,
            ),
        )
    }
}

@Composable
private fun CashConfirmationDialog(
    customerName: String,
    packageName: String,
    weight: String?,
    clothesAmount: String?,
    totalAmount: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { dialogWindow?.setDimAmount(0.4f) }

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = AddOrderLayout.DialogMaxWidth)
                .fillMaxWidth()
                .clip(CardShape)
                .background(AddOrderColors.Surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Konfirmasi Pesanan Tunai",
                    textAlign = TextAlign.Center,
                    style = inter(18.sp, FontWeight.SemiBold),
                )
                Text(
                    text = "Periksa kembali rincian pesanan tunai sebelum menyimpan.",
                    textAlign = TextAlign.Center,
                    style = inter(13.sp, color = AddOrderColors.Muted, lineHeight = 18.sp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AddOrderColors.Background)
                    .border(1.dp, AddOrderColors.Border, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DialogInfoRow("Pelanggan", customerName)
                DialogInfoRow("Layanan", packageName)
                if (!weight.isNullOrBlank()) {
                    DialogInfoRow("Berat", weight)
                }
                if (!clothesAmount.isNullOrBlank()) {
                    DialogInfoRow("Helai", clothesAmount)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AddOrderColors.Border)
                )
                DialogInfoRow("Total Tagihan", totalAmount, isBold = true)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogButton("Batal", primary = false, onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogButton("Konfirmasi", primary = true, onClick = onConfirm, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DialogInfoRow(label: String, value: String, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = inter(13.sp, if (isBold) FontWeight.SemiBold else FontWeight.Normal, AddOrderColors.Muted)
        )
        Text(
            text = value,
            textAlign = TextAlign.End,
            style = inter(
                13.sp,
                if (isBold) FontWeight.Bold else FontWeight.Medium,
                if (isBold) AddOrderColors.Primary else AddOrderColors.Text
            )
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Preview                                                                   */
/* -------------------------------------------------------------------------- */

@Preview(name = "Phone 393x852", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun AddOrderPhonePreview() = AddOrderScreenContent()
