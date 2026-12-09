package com.example.bpp_laundry.data.model

import com.google.gson.annotations.SerializedName

data class OrderBaseResponse<T>(
    @SerializedName("success")
    val success: Boolean? = null,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("data")
    val data: T? = null
)

data class CreateOrderRequest(
    @SerializedName("order_code")
    val orderCode: String,
    @SerializedName("customer_id")
    val customerId: Int,
    @SerializedName("created_by")
    val createdBy: Int,
    @SerializedName("received_at")
    val receivedAt: String? = null,
    @SerializedName("completed_at")
    val completedAt: String? = null,
    @SerializedName("payment_status")
    val paymentStatus: String = "unpaid",
    @SerializedName("needs_delivery")
    val needsDelivery: Boolean = false
)

data class UpdateOrderRequest(
    @SerializedName("id")
    val id: Int,
    @SerializedName("order_code")
    val orderCode: String? = null,
    @SerializedName("customer_id")
    val customerId: Int? = null,
    @SerializedName("created_by")
    val createdBy: Int? = null,
    @SerializedName("received_at")
    val receivedAt: String? = null,
    @SerializedName("completed_at")
    val completedAt: String? = null,
    @SerializedName("payment_status")
    val paymentStatus: String? = null,
    @SerializedName("needs_delivery")
    val needsDelivery: Boolean? = null
)

data class OrderResponse(
    @SerializedName("id")
    val id: Int,
    @SerializedName("order_code")
    val orderCode: String? = null,
    @SerializedName("customer_id")
    val customerId: Int? = null,
    @SerializedName("customer_name")
    val customerName: String? = null,
    @SerializedName("customer_phone")
    val customerPhone: String? = null,
    @SerializedName("created_by")
    val createdBy: Int? = null,
    @SerializedName("received_at")
    val receivedAt: String? = null,
    @SerializedName("completed_at")
    val completedAt: String? = null,
    @SerializedName("payment_status")
    val paymentStatus: String? = null,
    @SerializedName("needs_delivery")
    val needsDelivery: Any? = null
) {
    val isDeliveryNeeded: Boolean
        get() = when (needsDelivery) {
            is Boolean -> needsDelivery
            is Number -> needsDelivery.toInt() == 1
            is String -> needsDelivery == "1" || needsDelivery.equals("true", ignoreCase = true)
            else -> false
        }
}

data class CreateOrderItemRequest(
    @SerializedName("order_id")
    val orderId: Int,
    @SerializedName("package_id")
    val packageId: Int,
    @SerializedName("weight_kg")
    val weightKg: Double? = null,
    @SerializedName("clothes_amount")
    val clothesAmount: Int? = null
)

data class OrderItemResponse(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("order_id")
    val orderId: Int? = null,
    @SerializedName("order_code")
    val orderCode: String? = null,
    @SerializedName("package_id")
    val packageId: Int? = null,
    @SerializedName("package_name")
    val packageName: String? = null,
    @SerializedName("price_per_kg")
    val pricePerKg: Double? = null,
    @SerializedName("price_per_clothes")
    val pricePerClothes: Double? = null,
    @SerializedName("weight_kg")
    val weightKg: Double? = null,
    @SerializedName("clothes_amount")
    val clothesAmount: Int? = null
)

data class CreateOrderCheckpointRequest(
    @SerializedName("order_id")
    val orderId: Int,
    @SerializedName("checkpoint_id")
    val checkpointId: Int,
    @SerializedName("user_id")
    val userId: Int? = null
)

data class OrderCheckpointResponse(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("order_id")
    val orderId: Int? = null,
    @SerializedName("order_code")
    val orderCode: String? = null,
    @SerializedName("checkpoint_id")
    val checkpointId: Int? = null,
    @SerializedName("checkpoint_name")
    val checkpointName: String? = null,
    @SerializedName("color_value")
    val colorValue: String? = null,
    @SerializedName("user_id")
    val userId: Int? = null
)

data class DokuQrisRequest(
    @SerializedName("order_code")
    val orderCode: String,
    @SerializedName("amount")
    val amount: Long,
    @SerializedName("customer_name")
    val customerName: String
)

data class DokuQrisResponse(
    @SerializedName("success")
    val success: Boolean = false,
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("invoice_number")
    val invoiceNumber: String? = null,
    @SerializedName("amount")
    val amount: Long? = null,
    @SerializedName("payment_url")
    val paymentUrl: String? = null,
    @SerializedName("qr_data")
    val qrData: String? = null
)
