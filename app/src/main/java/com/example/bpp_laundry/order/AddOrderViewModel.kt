package com.example.bpp_laundry.order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bpp_laundry.data.model.CustomerResponse
import com.example.bpp_laundry.data.model.PackageResponse
import com.example.bpp_laundry.data.repository.CustomerRepository
import com.example.bpp_laundry.data.repository.OrderRepository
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
    val paymentMethods: List<String> = listOf("Tunai", "QRIS"),
    val selectedPayment: String? = "Tunai",
    val isLoadingPackages: Boolean = false,
    val isLoadingCustomers: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isOrderCreated: Boolean = false
) {
    val weightValue: Double? get() = weight.replace(',', '.').toDoubleOrNull()
    val clothesAmountValue: Int? get() = if (isWhiteClothes) clothesAmount.toIntOrNull() else null

    val rateKg: Long get() = selectedPackage?.pricePerKg?.roundToLong() ?: 0L
    val rateClothes: Long get() = if (isWhiteClothes) (selectedPackage?.pricePerClothes?.roundToLong() ?: 0L) else 0L

    val totalKg: Long get() = ((weightValue ?: 0.0) * rateKg).roundToLong()
    val totalClothes: Long get() = ((clothesAmountValue ?: 0) * rateClothes)
    val total: Long get() = totalKg + totalClothes

    val isDirty: Boolean
        get() = customerQuery.isNotBlank() || selectedPackage != null || weight.isNotBlank() ||
                (isWhiteClothes && clothesAmount.isNotBlank()) || isWhiteClothes || isBayarSekarang || isDelivery

    val canSave: Boolean
        get() = (selectedCustomer != null || customerQuery.isNotBlank()) &&
                selectedPackage != null &&
                ((weightValue != null && weightValue!! > 0.0) || (isWhiteClothes && clothesAmountValue != null && clothesAmountValue!! > 0)) &&
                selectedPayment != null &&
                !isSubmitting
}

class AddOrderViewModel(
    private val packageRepository: PackageRepository = PackageRepository(),
    private val customerRepository: CustomerRepository = CustomerRepository(),
    private val orderRepository: OrderRepository = OrderRepository(),
    val currentUserId: Int = 3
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

    fun onCustomerSelected(customer: CustomerResponse) {
        _uiState.update {
            it.copy(
                customerQuery = customer.name,
                selectedCustomer = customer,
                customerSuggestions = emptyList()
            )
        }
    }

    fun onPackageSelected(pkg: PackageResponse) {
        _uiState.update {
            it.copy(selectedPackage = pkg)
        }
    }

    fun onWeightChange(weight: String) {
        _uiState.update { it.copy(weight = weight) }
    }

    fun onClothesAmountChange(amount: String) {
        if (!_uiState.value.isWhiteClothes) return
        val sanitized = amount.filter(Char::isDigit).take(4)
        _uiState.update { it.copy(clothesAmount = sanitized) }
    }

    fun onWhiteClothesToggle(checked: Boolean) {
        _uiState.update {
            it.copy(
                isWhiteClothes = checked,
                clothesAmount = if (checked) it.clothesAmount else ""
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
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isOrderCreated = true,
                        successMessage = "Pesanan ${order.orderCode ?: ""} berhasil disimpan!"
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
