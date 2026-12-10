package com.example.bpp_laundry.data.remote

import com.example.bpp_laundry.security.KeystoreTokenManager
import com.example.bpp_laundry.security.SecurityAuditLogger
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    /**
     * CATATAN UNTUK KONEKSI HTTPS KE SERVER LOKAL:
     * - Emulator Android Studio: "https://10.0.2.2/"
     * - Real Device (HP Fisik): "https://192.168.1.14/"
     * Sertifikat TLS lokal di-pin melalui res/xml/network_security_config.xml.
     */
    private const val BASE_URL = "https://192.168.1.14/"

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val token = KeystoreTokenManager.getToken()
                val reqBuilder = original.newBuilder()
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                val request = reqBuilder.build()
                val response = chain.proceed(request)

                if (response.code == 401 || response.code == 403) {
                    val path = request.url.encodedPath
                    SecurityAuditLogger.logAccessDenied(
                        endpoint = path,
                        httpCode = response.code,
                        reason = response.message.ifBlank { "Unauthorized/Forbidden" }
                    )
                    // Jika token sesi ditolak/kedaluwarsa pada endpoint terproteksi, paksa hapus sesi lokal
                    if (response.code == 401 && !path.endsWith("auth-user.php") && !token.isNullOrBlank()) {
                        KeystoreTokenManager.clearSession()
                    }
                }
                response
            }
            .build()
    }

    val instance: ApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        retrofit.create(ApiService::class.java)
    }
}
