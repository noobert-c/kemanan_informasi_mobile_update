package com.example.bpp_laundry.data.repository

import com.example.bpp_laundry.data.model.BaseResponse
import com.example.bpp_laundry.data.model.CreateOtpRequest
import com.example.bpp_laundry.data.model.CreateOtpResponse
import com.example.bpp_laundry.data.model.LoginRequest
import com.example.bpp_laundry.data.model.LoginResponse
import com.example.bpp_laundry.data.model.RegisterRequest
import com.example.bpp_laundry.data.model.RegisterResponse
import com.example.bpp_laundry.data.model.UpdateOtpStatusRequest
import com.example.bpp_laundry.data.model.UpdateUserRequest
import com.example.bpp_laundry.data.model.UserData
import com.example.bpp_laundry.data.remote.ApiService
import com.example.bpp_laundry.data.remote.RetrofitClient
import com.example.bpp_laundry.security.KeystoreTokenManager
import com.example.bpp_laundry.security.SecurityAuditLogger
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository(
    private val apiService: ApiService = RetrofitClient.instance
) {
    suspend fun login(email: String, password: String): Result<LoginResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.login(LoginRequest(email = email, password = password))
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val token = body.token
                val userId = body.data?.id
                if (!token.isNullOrBlank() && userId != null) {
                    KeystoreTokenManager.saveSession(
                        token = token,
                        userId = userId,
                        fullName = body.data.fullName
                    )
                }
                Result.success(body)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, LoginResponse::class.java)
                    parsed?.message ?: "Gagal login (${response.code()})"
                } catch (e: Exception) {
                    "Gagal login (${response.code()})"
                }
                SecurityAuditLogger.logLoginFailed(email, "HTTP ${response.code()}: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            SecurityAuditLogger.logLoginFailed(email, e.localizedMessage ?: "Network error")
            Result.failure(
                Exception(e.localizedMessage ?: "Tidak dapat terhubung ke server HTTPS lokal. Pastikan server aktif.")
            )
        }
    }

    suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Cabut token di server terlebih dahulu, lalu selalu bersihkan Android Keystore lokal
            runCatching { apiService.logout() }
            KeystoreTokenManager.clearSession()
            Result.success(Unit)
        } catch (e: Exception) {
            KeystoreTokenManager.clearSession()
            Result.success(Unit)
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String?,
        password: String
    ): Result<RegisterResponse> = withContext(Dispatchers.IO) {
        try {
            val request = RegisterRequest(
                fullName = fullName,
                email = email,
                phone = if (phone.isNullOrBlank()) null else phone.trim(),
                password = password
            )
            val response = apiService.register(request)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, RegisterResponse::class.java)
                    parsed?.message ?: "Gagal mendaftar (${response.code()})"
                } catch (e: Exception) {
                    "Gagal mendaftar (${response.code()})"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(
                Exception(e.localizedMessage ?: "Tidak dapat terhubung ke server lokal. Pastikan server aktif.")
            )
        }
    }

    suspend fun findUserByEmail(email: String): Result<UserData?> = withContext(Dispatchers.IO) {
        try {
            val clean = email.trim()
            val response = apiService.getAllUsers(lookup = clean)
            if (response.isSuccessful && response.body() != null) {
                val users = response.body()?.data.orEmpty()
                val inputDigits = clean.filter { it.isDigit() }.replaceFirst(Regex("^(62|0)"), "")
                val found = users.firstOrNull { user ->
                    val userPhoneDigits = (user.phone ?: "").filter { it.isDigit() }.replaceFirst(Regex("^(62|0)"), "")
                    user.email.equals(clean, ignoreCase = true) ||
                        (inputDigits.isNotEmpty() && userPhoneDigits == inputDigits)
                }
                Result.success(found)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, BaseResponse::class.java)
                    parsed?.message ?: "Gagal mengambil data user (${response.code()})"
                } catch (e: Exception) {
                    "Gagal mengambil data user (${response.code()})"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(
                Exception(e.localizedMessage ?: "Tidak dapat terhubung ke server lokal.")
            )
        }
    }

    suspend fun createOtp(userId: Int, expiresInSeconds: Int = 300): Result<CreateOtpResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.createOtp(CreateOtpRequest(userId = userId, expiresInSeconds = expiresInSeconds))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, BaseResponse::class.java)
                    parsed?.message ?: "Gagal membuat kode OTP (${response.code()})"
                } catch (e: Exception) {
                    "Gagal membuat kode OTP (${response.code()})"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(
                Exception(e.localizedMessage ?: "Gagal membuat kode OTP.")
            )
        }
    }

    suspend fun updateOtpStatus(otpId: Int, userId: Int, used: Boolean, code: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.updateOtpStatus(
                id = otpId,
                userId = userId,
                request = UpdateOtpStatusRequest(used = used, code = code)
            )
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, BaseResponse::class.java)
                    parsed?.message ?: "Gagal memperbarui status OTP (${response.code()})"
                } catch (e: Exception) {
                    "Gagal memperbarui status OTP (${response.code()})"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(
                Exception(e.localizedMessage ?: "Gagal memverifikasi OTP.")
            )
        }
    }

    suspend fun updateUserPassword(
        userId: Int,
        fullName: String,
        email: String,
        phone: String?,
        newPassword: String,
        otpId: Int? = null,
        otpCode: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val request = UpdateUserRequest(
                fullName = fullName,
                email = email,
                phone = phone,
                password = newPassword,
                otpId = otpId,
                otpCode = otpCode
            )
            val response = apiService.updateUser(id = userId, request = request)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = try {
                    val parsed = Gson().fromJson(errorBody, BaseResponse::class.java)
                    parsed?.message ?: "Gagal memperbarui kata sandi (${response.code()})"
                } catch (e: Exception) {
                    "Gagal memperbarui kata sandi (${response.code()})"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(
                Exception(e.localizedMessage ?: "Gagal memperbarui kata sandi.")
            )
        }
    }
}
