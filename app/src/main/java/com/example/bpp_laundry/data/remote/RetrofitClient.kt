package com.example.bpp_laundry.data.remote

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

    val instance: ApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        retrofit.create(ApiService::class.java)
    }
}
