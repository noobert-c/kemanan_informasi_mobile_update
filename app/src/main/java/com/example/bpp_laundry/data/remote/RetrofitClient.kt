package com.example.bpp_laundry.data.remote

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
                val request = chain.request()
                val response = chain.proceed(request)
                if (response.code == 401 || response.code == 403) {
                    SecurityAuditLogger.logAccessDenied(
                        endpoint = request.url.encodedPath,
                        httpCode = response.code,
                        reason = response.message.ifBlank { "Unauthorized/Forbidden" }
                    )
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
