package com.example.bpp_laundry.data.model

import com.google.gson.annotations.SerializedName

data class WhatsAppSettingsResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: WhatsAppSettingsData? = null
)

data class WhatsAppSettingsData(
    @SerializedName("id") val id: Int? = 1,
    @SerializedName("token") val token: String? = null,
    @SerializedName("business_number") val businessNumber: String? = null,
    @SerializedName("business_name") val businessName: String? = null,
    @SerializedName("device_status") val deviceStatus: String? = null,
    @SerializedName("destination_number") val destinationNumber: String? = null,
    @SerializedName("special_info") val specialInfo: String? = null,
    @SerializedName("default_template") val defaultTemplate: String? = null
)

data class WhatsAppConnectRequest(
    @SerializedName("token") val token: String
)

data class WhatsAppSimulateRequest(
    @SerializedName("token") val token: String? = null,
    @SerializedName("destination_number") val destinationNumber: String,
    @SerializedName("special_info") val specialInfo: String? = null
)

data class WhatsAppSaveRequest(
    @SerializedName("token") val token: String? = null,
    @SerializedName("destination_number") val destinationNumber: String? = null,
    @SerializedName("special_info") val specialInfo: String? = null,
    @SerializedName("default_template") val defaultTemplate: String? = null
)

data class WhatsAppSimulateResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null,
    @SerializedName("sent_message") val sentMessage: String? = null
)

data class WhatsAppSendNotaRequest(
    @SerializedName("destination_number") val destinationNumber: String,
    @SerializedName("order_code") val orderCode: String,
    @SerializedName("customer_name") val customerName: String,
    @SerializedName("package_info") val packageInfo: String,
    @SerializedName("total_text") val totalText: String,
    @SerializedName("payment_status") val paymentStatus: String,
    @SerializedName("estimation_text") val estimationText: String = ""
)
