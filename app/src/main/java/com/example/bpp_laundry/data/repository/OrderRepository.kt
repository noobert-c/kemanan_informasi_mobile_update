package com.example.bpp_laundry.data.repository

import com.example.bpp_laundry.data.model.CreateOrderCheckpointRequest
import com.example.bpp_laundry.data.model.CreateOrderItemRequest
import com.example.bpp_laundry.data.model.CreateOrderRequest
import com.example.bpp_laundry.data.model.OrderBaseResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.remote.ApiService
import com.example.bpp_laundry.data.remote.RetrofitClient
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderRepository(
    private val apiService: ApiService = RetrofitClient.instance
) {
    suspend fun createFullOrder(
        customerId: Int,
        packageId: Int,
        weightKg: Double?,
        clothesAmount: Int?,
        paymentStatus: String = "unpaid",
        needsDelivery: Boolean = false,
        createdBy: Int = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId(),
        initialCheckpointId: Int = 2
    ): Result<OrderResponse> = withContext(Dispatchers.IO) {
        try {
            // 1. Generate unique order code (max 50 chars)
            val timeStamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(Date())
            val randomSuffix = (100..999).random()
            val orderCode = "ORD-$timeStamp-$randomSuffix"

            // Local received_at timestamp in MySQL DATETIME format (YYYY-MM-DD HH:MM:SS)
            val localReceivedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

            // 2. Create Order in orders.php
            val orderRequest = CreateOrderRequest(
                orderCode = orderCode,
                customerId = customerId,
                createdBy = createdBy,
                receivedAt = localReceivedAt,
                paymentStatus = paymentStatus,
                needsDelivery = needsDelivery
            )
            val orderRes = apiService.createOrder(orderRequest)
            if (!orderRes.isSuccessful || orderRes.body()?.data == null) {
                val errorMsg = parseErrorMessage(orderRes.errorBody()?.string())
                    ?: "Gagal membuat pesanan (${orderRes.code()})"
                return@withContext Result.failure(Exception(errorMsg))
            }

            val createdOrder = orderRes.body()!!.data!!
            val orderId = createdOrder.id

            // 3. Create Order Item in order_items.php
            val itemRequest = CreateOrderItemRequest(
                orderId = orderId,
                packageId = packageId,
                weightKg = weightKg,
                clothesAmount = clothesAmount
            )
            val itemRes = apiService.createOrderItem(itemRequest)
            if (!itemRes.isSuccessful) {
                val errorMsg = parseErrorMessage(itemRes.errorBody()?.string())
                    ?: "Pesanan dibuat, tetapi gagal menambahkan item (${itemRes.code()})"
                return@withContext Result.failure(Exception(errorMsg))
            }

            // 4. Create Initial Order Checkpoint in order_checkpoints.php (default checkpoint_id = 2)
            val checkpointRequest = CreateOrderCheckpointRequest(
                orderId = orderId,
                checkpointId = initialCheckpointId,
                userId = createdBy
            )
            apiService.createOrderCheckpoint(checkpointRequest)

            Result.success(createdOrder)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Terjadi kesalahan saat menyimpan pesanan"))
        }
    }

    suspend fun getOrderById(orderId: Int): Result<OrderResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getOrderById(id = orderId)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string())
                    ?: "Gagal memuat pesanan (${response.code()})"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Gagal terhubung ke server pesanan"))
        }
    }

    suspend fun updateOrder(request: com.example.bpp_laundry.data.model.UpdateOrderRequest): Result<OrderResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.updateOrder(request)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string())
                    ?: "Gagal memperbarui pesanan (${response.code()})"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Gagal terhubung ke server pesanan"))
        }
    }

    suspend fun addOrderCheckpoint(
        orderId: Int,
        checkpointId: Int,
        userId: Int = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
    ): Result<com.example.bpp_laundry.data.model.OrderCheckpointResponse> = withContext(Dispatchers.IO) {
        try {
            val request = CreateOrderCheckpointRequest(
                orderId = orderId,
                checkpointId = checkpointId,
                userId = userId
            )
            val response = apiService.createOrderCheckpoint(request)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string())
                    ?: "Gagal menambahkan checkpoint (${response.code()})"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Gagal terhubung ke server checkpoint"))
        }
    }

    suspend fun getOrders(createdBy: Int? = null): Result<List<OrderResponse>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getOrders(createdBy = createdBy)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = parseErrorMessage(response.errorBody()?.string())
                    ?: "Gagal memuat pesanan (${response.code()})"
                android.util.Log.e("OrderRepository", "getOrders response failed: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            android.util.Log.e("OrderRepository", "getOrders exception: ${e.message}", e)
            Result.failure(Exception(e.localizedMessage ?: "Gagal terhubung ke server pesanan"))
        }
    }

    suspend fun getOrderItems(orderId: Int? = null): Result<List<com.example.bpp_laundry.data.model.OrderItemResponse>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getOrderItems(orderId = orderId)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                android.util.Log.e("OrderRepository", "getOrderItems failed: ${response.code()}")
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            android.util.Log.e("OrderRepository", "getOrderItems exception: ${e.message}", e)
            Result.success(emptyList())
        }
    }

    suspend fun getOrderCheckpoints(orderId: Int? = null): Result<List<com.example.bpp_laundry.data.model.OrderCheckpointResponse>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getOrderCheckpoints(orderId = orderId)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                android.util.Log.e("OrderRepository", "getOrderCheckpoints failed: ${response.code()}")
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            android.util.Log.e("OrderRepository", "getOrderCheckpoints exception: ${e.message}", e)
            Result.success(emptyList())
        }
    }

    private fun parseErrorMessage(errorJson: String?): String? {
        if (errorJson.isNullOrBlank()) return null
        return try {
            val parsed = Gson().fromJson(errorJson, OrderBaseResponse::class.java)
            parsed?.message
        } catch (e: Exception) {
            null
        }
    }
}
