package com.example.bpp_laundry.order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bpp_laundry.data.model.CustomerResponse
import com.example.bpp_laundry.data.model.PackageResponse
import com.example.bpp_laundry.data.repository.CustomerRepository
import com.example.bpp_laundry.data.repository.OrderRepository
import com.example.bpp_laundry.data.model.WhatsAppSendNotaRequest
import com.example.bpp_laundry.data.remote.RetrofitClient
import java.text.NumberFormat
import java.util.Locale
import com.example.bpp_laundry.data.repository.PackageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

data class AddOrderUiState(
    val customers: List<CustomerResponse> = emptyList(),
    val customerQuery: String = "",
    val selectedCustomer: CustomerResponse? = null,
    val customerSuggestions: List<CustomerResponse> = emptyList(),
    val packages: List<PackageResponse> = emptyList(),
    val selectedPackage: PackageResponse? = null,
    val weight: String = "",
    val clothesAmount: String = "",
    val isWhiteClothes: Boolean = false,
    val isBayarSekarang: Boolean = false,
    val isDelivery: Boolean = false,
    val hasCustomerAddress: Boolean = false,
    val isCheckingAddress: Boolean = false,
    val deliveryFee: Long = 0L,
    val deliveryDistanceKm: Double = 0.0,
    val paymentMethods: List<String> = listOf("Tunai", "QRIS"),
    val selectedPayment: String? = "Tunai",
    val isLoadingPackages: Boolean = false,
    val isLoadingCustomers: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isOrderCreated: Boolean = false
) {
    // Hanya salah satu yang boleh diisi: jika isWhiteClothes aktif maka clothesAmount, jika tidak maka weight
    val weightValue: Double? get() = if (!isWhiteClothes) weight.replace(',', '.').toDoubleOrNull() else null
    val clothesAmountValue: Int? get() = if (isWhiteClothes) clothesAmount.toIntOrNull() else null

    val rateKg: Long get() = if (!isWhiteClothes) (selectedPackage?.pricePerKg?.roundToLong() ?: 0L) else 0L
    val rateClothes: Long get() = if (isWhiteClothes) (selectedPackage?.pricePerClothes?.roundToLong() ?: 0L) else 0L

    val totalKg: Long get() = ((weightValue ?: 0.0) * rateKg).roundToLong()
    val totalClothes: Long get() = ((clothesAmountValue ?: 0) * rateClothes)
    val total: Long get() = (if (isWhiteClothes) totalClothes else totalKg) + (if (isDelivery) deliveryFee else 0L)

    val isDirty: Boolean
        get() = customerQuery.isNotBlank() || selectedPackage != null || weight.isNotBlank() ||
                clothesAmount.isNotBlank() || isWhiteClothes || isBayarSekarang || isDelivery

    val canSave: Boolean
        get() = (selectedCustomer != null || customerQuery.isNotBlank()) &&
                selectedPackage != null &&
                ((!isWhiteClothes && weightValue != null && weightValue!! > 0.0) ||
                 (isWhiteClothes && clothesAmountValue != null && clothesAmountValue!! > 0)) &&
                selectedPayment != null &&
                !isSubmitting
}

data class OrderPrefill(
    val customerName: String = "",
    val packageName: String = "",
    val weightKg: String = "",
    val clothesAmount: String = "",
    val isWhiteClothes: Boolean = false,
    val isDelivery: Boolean = false
)

class AddOrderViewModel(
    private val packageRepository: PackageRepository = PackageRepository(),
    private val customerRepository: CustomerRepository = CustomerRepository(),
    private val orderRepository: OrderRepository = OrderRepository(),
    val currentUserId: Int = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddOrderUiState())
    val uiState: StateFlow<AddOrderUiState> = _uiState.asStateFlow()

    private var allCustomers: List<CustomerResponse> = emptyList()

    init {
        loadData()
    }

    fun loadData() {
        loadPackages()
        loadCustomers()
    }

    private fun loadPackages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPackages = true) }
            val result = packageRepository.getPackages()
            result.onSuccess { pkgList ->
                _uiState.update { current ->
                    current.copy(
                        packages = pkgList,
                        selectedPackage = current.selectedPackage ?: pkgList.firstOrNull(),
                        isLoadingPackages = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingPackages = false,
                        errorMessage = "Gagal memuat paket: ${err.message}"
                    )
                }
            }
        }
    }

    private fun loadCustomers() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCustomers = true) }
            val result = customerRepository.getCustomers(userId = currentUserId)
            result.onSuccess { custList ->
                allCustomers = custList
                _uiState.update {
                    it.copy(
                        customers = custList,
                        customerSuggestions = custList,
                        isLoadingCustomers = false
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingCustomers = false) }
            }
        }
    }

    fun onCustomerQueryChange(query: String) {
        val filtered = if (query.isBlank()) {
            allCustomers
        } else {
            allCustomers.filter {
                it.name.contains(query, ignoreCase = true) ||
                (!it.phone.isNullOrBlank() && it.phone.contains(query))
            }
        }

        _uiState.update {
            it.copy(
                customerQuery = query,
                selectedCustomer = if (it.selectedCustomer?.name.equals(query, ignoreCase = true)) it.selectedCustomer else null,
                customerSuggestions = filtered
            )
        }
    }

    private data class CachedAddressInfo(
        val hasAddress: Boolean,
        val distanceKm: Double = 0.0,
        val deliveryFee: Long = 0L
    )

    private val addressCache = mutableMapOf<Int, CachedAddressInfo>()
    private var addressCheckJob: kotlinx.coroutines.Job? = null

    private fun calculateAccurateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        val straightDistance = earthRadius * c
        return when {
            straightDistance <= 300.0 -> straightDistance * 1.10
            straightDistance <= 1000.0 -> straightDistance * 1.18
            else -> straightDistance * 1.25
        }
    }

    fun onCustomerSelected(customer: CustomerResponse) {
        addressCache[customer.id]?.let { cached ->
            _uiState.update {
                it.copy(
                    customerQuery = customer.name,
                    selectedCustomer = customer,
                    customerSuggestions = emptyList(),
                    hasCustomerAddress = cached.hasAddress,
                    isCheckingAddress = false,
                    deliveryDistanceKm = cached.distanceKm,
                    deliveryFee = cached.deliveryFee,
                    isDelivery = if (cached.hasAddress) it.isDelivery else false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                customerQuery = customer.name,
                selectedCustomer = customer,
                customerSuggestions = emptyList(),
                hasCustomerAddress = false,
                isCheckingAddress = true,
                deliveryDistanceKm = 0.0,
                deliveryFee = 0L,
                isDelivery = false
            )
        }
        addressCheckJob?.cancel()
        addressCheckJob = viewModelScope.launch {
            val info = try {
                val targetUserId = customer.userId ?: customer.id
                val res = RetrofitClient.instance.getCustomerAddresses(targetUserId, customer.id)
                val firstAddr = res.body()?.data?.firstOrNull()
                if (res.isSuccessful && firstAddr != null) {
                    val custLat = (firstAddr["latitude"] as? Number)?.toDouble()
                        ?: firstAddr["latitude"]?.toString()?.toDoubleOrNull()
                    val custLng = (firstAddr["longitude"] as? Number)?.toDouble()
                        ?: firstAddr["longitude"]?.toString()?.toDoubleOrNull()

                    var distKm = 0.0
                    var fee = 0L
                    if (custLat != null && custLng != null) {
                        val bizRes = RetrofitClient.instance.getBusinessAddress(targetUserId)
                        val biz = bizRes.body()?.data?.firstOrNull()
                        val bizLat = biz?.latitude?.toDoubleOrNull()
                        val bizLng = biz?.longitude?.toDoubleOrNull()

                        val feeRes = RetrofitClient.instance.getDeliveryFees(targetUserId)
                        val feePer100m = (feeRes.body()?.data?.firstOrNull { it.id == 3 }
                            ?: feeRes.body()?.data?.firstOrNull())?.fee?.toDoubleOrNull() ?: 0.0

                        if (bizLat != null && bizLng != null) {
                            val distMeters = calculateAccurateDistanceMeters(bizLat, bizLng, custLat, custLng)
                            distKm = distMeters / 1000.0
                            fee = (kotlin.math.ceil(distMeters / 100.0) * feePer100m).toLong()
                        }
                    }
                    CachedAddressInfo(hasAddress = true, distanceKm = distKm, deliveryFee = fee)
                } else {
                    CachedAddressInfo(hasAddress = false)
                }
            } catch (_: Exception) {
                CachedAddressInfo(hasAddress = false)
            }
            addressCache[customer.id] = info
            _uiState.update {
                it.copy(
                    hasCustomerAddress = info.hasAddress,
                    isCheckingAddress = false,
                    deliveryDistanceKm = info.distanceKm,
                    deliveryFee = info.deliveryFee,
                    isDelivery = if (info.hasAddress) it.isDelivery else false
                )
            }
        }
    }

    fun onPackageSelected(pkg: PackageResponse) {
        _uiState.update {
            it.copy(selectedPackage = pkg)
        }
    }

    fun onWeightChange(weight: String) {
        // Jika mengisi berat cucian, kosongkan mode pakaian per helai
        _uiState.update {
            it.copy(
                weight = weight,
                isWhiteClothes = false,
                clothesAmount = ""
            )
        }
    }

    fun onClothesAmountChange(amount: String) {
        val sanitized = amount.filter(Char::isDigit).take(4)
        // Jika mengisi jumlah helai pakaian, kosongkan berat cucian
        _uiState.update {
            it.copy(
                clothesAmount = sanitized,
                isWhiteClothes = true,
                weight = ""
            )
        }
    }

    fun onWhiteClothesToggle(checked: Boolean) {
        _uiState.update {
            it.copy(
                isWhiteClothes = checked,
                clothesAmount = if (checked) it.clothesAmount else "",
                weight = if (checked) "" else it.weight
            )
        }
    }

    fun onBayarSekarangToggle(checked: Boolean) {
        _uiState.update { it.copy(isBayarSekarang = checked) }
    }

    fun onDeliveryToggle(checked: Boolean) {
        _uiState.update { it.copy(isDelivery = checked) }
    }

    fun onPaymentSelected(payment: String) {
        _uiState.update { it.copy(selectedPayment = payment) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun resetForm() {
        addressCheckJob?.cancel()
        _uiState.update { current ->
            AddOrderUiState(
                customers = current.customers,
                packages = current.packages,
                isLoadingPackages = current.isLoadingPackages
            )
        }
    }

    fun applyPrefill(prefill: OrderPrefill) {
        val current = _uiState.value
        val matchedCustomer = current.customers.firstOrNull {
            it.name.equals(prefill.customerName.trim(), ignoreCase = true)
        }
        val matchedPackage = current.packages.firstOrNull {
            it.name.equals(prefill.packageName.trim(), ignoreCase = true) ||
                prefill.packageName.contains(it.name, ignoreCase = true)
        }
        _uiState.update {
            it.copy(
                customerQuery = matchedCustomer?.name ?: prefill.customerName,
                selectedCustomer = matchedCustomer,
                selectedPackage = matchedPackage ?: it.selectedPackage,
                isWhiteClothes = prefill.isWhiteClothes,
                weight = if (!prefill.isWhiteClothes) prefill.weightKg else "",
                clothesAmount = if (prefill.isWhiteClothes) prefill.clothesAmount else "",
                isDelivery = prefill.isDelivery,
                hasCustomerAddress = matchedCustomer != null || prefill.isDelivery
            )
        }
        if (matchedCustomer != null) {
            onCustomerSelected(matchedCustomer)
        }
    }

    fun refreshPackages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPackages = true) }
            try {
                val pkgRes = packageRepository.getPackages()
                _uiState.update {
                    it.copy(
                        packages = pkgRes.getOrNull() ?: it.packages,
                        isLoadingPackages = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingPackages = false) }
            }
        }
    }

    fun saveOrder(onSaved: () -> Unit = {}) {
        val state = _uiState.value
        if (!state.canSave) return

        val pkg = state.selectedPackage ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

            // 1. Dapatkan customer_id atau buat baru bila belum ada
            val customerId: Int = try {
                if (state.selectedCustomer != null) {
                    state.selectedCustomer.id
                } else {
                    // Cek apakah customerQuery cocok dengan salah satu customer
                    val existing = allCustomers.firstOrNull { it.name.equals(state.customerQuery.trim(), ignoreCase = true) }
                    if (existing != null) {
                        existing.id
                    } else {
                        val createResult = customerRepository.createCustomer(
                            name = state.customerQuery.trim(),
                            phone = null,
                            userId = currentUserId
                        )
                        createResult.getOrThrow().id
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = "Gagal memproses customer: ${e.message}"
                    )
                }
                return@launch
            }

            // 2. Simpan order ke backend dengan initial checkpoint_id = 2
            val paymentStatus = if (state.isBayarSekarang || state.selectedPayment == "QRIS") "paid" else "unpaid"
            val orderResult = orderRepository.createFullOrder(
                customerId = customerId,
                packageId = pkg.id,
                weightKg = state.weightValue,
                clothesAmount = state.clothesAmountValue,
                paymentStatus = paymentStatus,
                needsDelivery = state.isDelivery,
                createdBy = currentUserId,
                initialCheckpointId = 2 // Default checkpoint id 2
            )

            orderResult.onSuccess { order ->
                // Kirim nota + QR kode pesanan ke WhatsApp pelanggan
                val resolvedCustomer = state.selectedCustomer
                    ?: allCustomers.firstOrNull { it.id == customerId }
                val phone = resolvedCustomer?.phone?.trim().orEmpty()
                val orderCode = order.orderCode?.trim()?.takeIf { it.isNotEmpty() } ?: "ORD-${order.id}"
                var waStatusInfo = ""
                if (phone.isNotEmpty()) {
                    val custName = (resolvedCustomer?.name ?: state.customerQuery).trim()
                    val pkgName = pkg.name ?: "Laundry"
                    val unitInfo = when {
                        (state.weightValue ?: 0.0) > 0.0 -> "${state.weightValue} kg"
                        (state.clothesAmountValue ?: 0) > 0 -> "${state.clothesAmountValue} helai"
                        else -> "-"
                    }
                    val totalNum = ((state.weightValue ?: 0.0) * (pkg.pricePerKg ?: 0.0) +
                        (state.clothesAmountValue ?: 0) * (pkg.pricePerClothes ?: 0.0)).toLong()
                    val totalFormatted = "Rp ${NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).format(totalNum)}"
                    val statusLabel = if (paymentStatus == "paid") "Lunas" else "Belum Lunas"

                    try {
                        val waRes = RetrofitClient.instance.sendWhatsAppNota(
                            WhatsAppSendNotaRequest(
                                destinationNumber = phone,
                                orderCode = orderCode,
                                customerName = custName,
                                packageInfo = "$pkgName - $unitInfo",
                                totalText = totalFormatted,
                                paymentStatus = statusLabel,
                                estimationText = if (pkg.estDays > 0) "Estimasi pengerjaan: ${pkg.estDays} hari" else ""
                            )
                        )
                        val body = waRes.body()
                        waStatusInfo = if (waRes.isSuccessful && body?.success == true) {
                            " • Nota WA terkirim ke $phone"
                        } else {
                            " • WA gagal: ${body?.message ?: "HTTP ${waRes.code()}"}"
                        }
                        android.util.Log.d("AddOrderVM", "WA Nota response: ${waRes.code()} ${body?.message}")
                    } catch (e: Exception) {
                        waStatusInfo = " • WA error: ${e.message}"
                        android.util.Log.e("AddOrderVM", "WA Nota error: ${e.message}", e)
                    }
                } else {
                    waStatusInfo = " • Nomor HP pelanggan kosong"
                    android.util.Log.w("AddOrderVM", "WA Nota dilewati: nomor HP pelanggan kosong")
                }

                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isOrderCreated = true,
                        successMessage = "Pesanan ${order.orderCode ?: ""} berhasil disimpan!$waStatusInfo"
                    )
                }
                onSaved()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Gagal menyimpan pesanan"
                    )
                }
            }
        }
    }
}
