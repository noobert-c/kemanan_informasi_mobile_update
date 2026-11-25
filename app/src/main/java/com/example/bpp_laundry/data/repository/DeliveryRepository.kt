package com.example.bpp_laundry.data.repository

import com.example.bpp_laundry.data.model.DeliveryResponse
import com.example.bpp_laundry.data.remote.ApiService
import com.example.bpp_laundry.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeliveryRepository(
    private val apiService: ApiService = RetrofitClient.instance
) {
    suspend fun getDeliveries(): Result<List<DeliveryResponse>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getDeliveries()
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                Result.failure(Exception(response.message().ifEmpty { "Gagal memuat data antar jemput" }))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
