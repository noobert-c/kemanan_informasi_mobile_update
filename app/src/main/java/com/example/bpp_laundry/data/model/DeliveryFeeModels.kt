package com.example.bpp_laundry.data.model

import com.google.gson.annotations.SerializedName

data class DeliveryFeeItem(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("user_id")
    val userId: Int? = null,
    @SerializedName("fee")
    val fee: String? = null
)

data class CreateDeliveryFeeRequest(
    @SerializedName("user_id")
    val userId: Int,
    @SerializedName("fee")
    val fee: String
)

data class UpdateDeliveryFeeRequest(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("user_id")
    val userId: Int? = null,
    @SerializedName("fee")
    val fee: String? = null
)
