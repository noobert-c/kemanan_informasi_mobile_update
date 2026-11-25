package com.example.bpp_laundry.data.model

import com.google.gson.annotations.SerializedName

data class DeliveryBaseResponse<T>(
    @SerializedName("success")
    val success: Boolean? = null,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("data")
    val data: T? = null
)

data class DeliveryOrderItem(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("deliveries_id")
    val deliveriesId: Int? = null,
    @SerializedName("package_id")
    val packageId: Int? = null,
    @SerializedName("clothes_amount")
    val clothesAmount: Int? = null,
    @SerializedName("package_name")
    val packageName: String? = null
)

data class DeliveryResponse(
    @SerializedName("id")
    val id: Int,
    @SerializedName("address_id")
    val addressId: Int? = null,
    @SerializedName("courier_id")
    val courierId: Int? = null,
    @SerializedName("payment_status")
    val paymentStatus: String? = null,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("fee_id")
    val feeId: Int? = null,
    @SerializedName("delivery_fee")
    val deliveryFee: String? = null,
    @SerializedName("customer_id")
    val customerId: Int? = null,
    @SerializedName("address")
    val address: String? = null,
    @SerializedName("latitude")
    val latitude: String? = null,
    @SerializedName("longitude")
    val longitude: String? = null,
    @SerializedName("customer_name")
    val customerName: String? = null,
    @SerializedName("customer_phone")
    val customerPhone: String? = null,
    @SerializedName("orders")
    val orders: List<DeliveryOrderItem> = emptyList()
)
