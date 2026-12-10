package com.example.bpp_laundry.data.remote

import com.example.bpp_laundry.data.model.BaseResponse
import com.example.bpp_laundry.data.model.CheckPointRequest
import com.example.bpp_laundry.data.model.CheckPointResponse
import com.example.bpp_laundry.data.model.ColorResponse
import com.example.bpp_laundry.data.model.CreateCustomerRequest
import com.example.bpp_laundry.data.model.CreateOrderCheckpointRequest
import com.example.bpp_laundry.data.model.CreateOrderItemRequest
import com.example.bpp_laundry.data.model.CreateOrderRequest
import com.example.bpp_laundry.data.model.CreateOtpRequest
import com.example.bpp_laundry.data.model.CreateOtpResponse
import com.example.bpp_laundry.data.model.CreatePackageCheckpointRequest
import com.example.bpp_laundry.data.model.CreatePackageRequest
import com.example.bpp_laundry.data.model.CustomerBaseResponse
import com.example.bpp_laundry.data.model.CustomerResponse
import com.example.bpp_laundry.data.model.LoginRequest
import com.example.bpp_laundry.data.model.LoginResponse
import com.example.bpp_laundry.data.model.OrderBaseResponse
import com.example.bpp_laundry.data.model.OrderCheckpointResponse
import com.example.bpp_laundry.data.model.OrderItemResponse
import com.example.bpp_laundry.data.model.OrderResponse
import com.example.bpp_laundry.data.model.PackageBaseResponse
import com.example.bpp_laundry.data.model.PackageCheckpointItem
import com.example.bpp_laundry.data.model.PackageResponse
import com.example.bpp_laundry.data.model.RegisterRequest
import com.example.bpp_laundry.data.model.RegisterResponse
import com.example.bpp_laundry.data.model.UpdateColorRequest
import com.example.bpp_laundry.data.model.UpdateOtpStatusRequest
import com.example.bpp_laundry.data.model.UpdatePackageCheckpointRequest
import com.example.bpp_laundry.data.model.UpdatePackageRequest
import com.example.bpp_laundry.data.model.UpdateUserRequest
import com.example.bpp_laundry.data.model.UserListResponse
import com.example.bpp_laundry.data.model.WhatsAppSettingsResponse
import com.example.bpp_laundry.data.model.WhatsAppConnectRequest
import com.example.bpp_laundry.data.model.WhatsAppSimulateRequest
import com.example.bpp_laundry.data.model.WhatsAppSimulateResponse
import com.example.bpp_laundry.data.model.WhatsAppSaveRequest
import com.example.bpp_laundry.data.model.WhatsAppSendNotaRequest
import com.example.bpp_laundry.data.model.DokuQrisRequest
import com.example.bpp_laundry.data.model.DokuQrisResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

interface ApiService {
    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/app-login/auth-user.php")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("keamanan_informasi/database/app-login/logout.php")
    suspend fun logout(): Response<BaseResponse<Unit>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/app-login/users.php")
    suspend fun register(
        @Body request: RegisterRequest
    ): Response<RegisterResponse>

    @GET("keamanan_informasi/database/app-login/users.php")
    suspend fun getAllUsers(
        @Query("lookup") lookup: String? = null
    ): Response<UserListResponse>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/app-login/users.php")
    suspend fun updateUser(
        @Query("id") id: Int,
        @Body request: UpdateUserRequest
    ): Response<BaseResponse<Unit>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/otp/otp_codes.php")
    suspend fun createOtp(
        @Body request: CreateOtpRequest
    ): Response<CreateOtpResponse>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/otp/otp_codes.php")
    suspend fun updateOtpStatus(
        @Query("id") id: Int,
        @Query("user_id") userId: Int,
        @Body request: UpdateOtpStatusRequest
    ): Response<BaseResponse<Unit>>

    // Colors API
    @GET("keamanan_informasi/database/checkpoints/colors.php")
    suspend fun getColors(): Response<List<ColorResponse>>

    @GET("keamanan_informasi/database/checkpoints/colors.php")
    suspend fun getColorById(
        @Query("id") id: Int
    ): Response<ColorResponse>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/checkpoints/colors.php")
    suspend fun updateColor(
        @Query("id") id: Int,
        @Body request: UpdateColorRequest
    ): Response<BaseResponse<Unit>>

    // Checkpoints API
    @GET("keamanan_informasi/database/checkpoints/checkpoints.php")
    suspend fun getCheckpoints(): Response<List<CheckPointResponse>>

    @GET("keamanan_informasi/database/checkpoints/checkpoints.php")
    suspend fun getCheckpointById(
        @Query("id") id: Int
    ): Response<CheckPointResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/checkpoints/checkpoints.php")
    suspend fun createCheckpoint(
        @Body request: CheckPointRequest
    ): Response<BaseResponse<Unit>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/checkpoints/checkpoints.php")
    suspend fun updateCheckpoint(
        @Query("id") id: Int,
        @Body request: CheckPointRequest
    ): Response<BaseResponse<Unit>>

    @DELETE("keamanan_informasi/database/checkpoints/checkpoints.php")
    suspend fun deleteCheckpoint(
        @Query("id") id: Int
    ): Response<BaseResponse<Unit>>

    // Packages API
    @GET("keamanan_informasi/database/packages/packages.php")
    suspend fun getPackages(
        @Query("id") id: Int? = null
    ): Response<PackageBaseResponse<List<PackageResponse>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/packages/packages.php")
    suspend fun createPackage(
        @Body request: CreatePackageRequest
    ): Response<PackageBaseResponse<PackageResponse>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/packages/packages.php")
    suspend fun updatePackage(
        @Body request: UpdatePackageRequest
    ): Response<PackageBaseResponse<PackageResponse>>

    @DELETE("keamanan_informasi/database/packages/packages.php")
    suspend fun deletePackage(
        @Query("id") id: Int
    ): Response<PackageBaseResponse<Unit>>

    // Package Checkpoints API
    @GET("keamanan_informasi/database/packages/package_checkpoints.php")
    suspend fun getPackageCheckpoints(
        @Query("id") id: Int? = null,
        @Query("package_id") packageId: Int? = null,
        @Query("checkpoint_id") checkpointId: Int? = null
    ): Response<PackageBaseResponse<List<PackageCheckpointItem>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/packages/package_checkpoints.php")
    suspend fun createPackageCheckpoint(
        @Body request: CreatePackageCheckpointRequest
    ): Response<PackageBaseResponse<PackageCheckpointItem>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/packages/package_checkpoints.php")
    suspend fun updatePackageCheckpoint(
        @Body request: UpdatePackageCheckpointRequest
    ): Response<PackageBaseResponse<PackageCheckpointItem>>

    @DELETE("keamanan_informasi/database/packages/package_checkpoints.php")
    suspend fun deletePackageCheckpoint(
        @Query("id") id: Int
    ): Response<PackageBaseResponse<Unit>>

    // Customers API
    @GET("keamanan_informasi/database/customers/customers.php")
    suspend fun getCustomers(
        @Query("user_id") userId: Int,
        @Query("id") id: Int? = null
    ): Response<CustomerBaseResponse<List<CustomerResponse>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/customers/customers.php")
    suspend fun createCustomer(
        @Body request: CreateCustomerRequest
    ): Response<CustomerBaseResponse<CustomerResponse>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/customers/customers.php")
    suspend fun updateCustomer(
        @Query("id") id: Int,
        @Query("user_id") userId: Int,
        @Body request: Map<String, String?>
    ): Response<CustomerBaseResponse<Any>>

    @DELETE("keamanan_informasi/database/customers/customers.php")
    suspend fun deleteCustomer(
        @Query("id") id: Int,
        @Query("user_id") userId: Int
    ): Response<CustomerBaseResponse<Any>>

    // Orders API
    @GET("keamanan_informasi/database/orders/orders.php")
    suspend fun getOrders(
        @Query("id") id: Int? = null,
        @Query("customer_id") customerId: Int? = null,
        @Query("created_by") createdBy: Int? = null
    ): Response<OrderBaseResponse<List<OrderResponse>>>

    @GET("keamanan_informasi/database/orders/orders.php")
    suspend fun getOrderById(
        @Query("id") id: Int
    ): Response<OrderBaseResponse<OrderResponse>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/orders/orders.php")
    suspend fun createOrder(
        @Body request: CreateOrderRequest
    ): Response<OrderBaseResponse<OrderResponse>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/orders/orders.php")
    suspend fun updateOrder(
        @Body request: com.example.bpp_laundry.data.model.UpdateOrderRequest
    ): Response<OrderBaseResponse<OrderResponse>>

    // Order Items API
    @GET("keamanan_informasi/database/orders/order_items.php")
    suspend fun getOrderItems(
        @Query("order_id") orderId: Int? = null
    ): Response<OrderBaseResponse<List<OrderItemResponse>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/orders/order_items.php")
    suspend fun createOrderItem(
        @Body request: CreateOrderItemRequest
    ): Response<OrderBaseResponse<OrderItemResponse>>

    // Order Checkpoints API
    @GET("keamanan_informasi/database/orders/order_checkpoints.php")
    suspend fun getOrderCheckpoints(
        @Query("order_id") orderId: Int? = null
    ): Response<OrderBaseResponse<List<OrderCheckpointResponse>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/orders/order_checkpoints.php")
    suspend fun createOrderCheckpoint(
        @Body request: CreateOrderCheckpointRequest
    ): Response<OrderBaseResponse<OrderCheckpointResponse>>

    // Deliveries API
    @GET("keamanan_informasi/database/deliveries/deliveries.php")
    suspend fun getDeliveries(): Response<com.example.bpp_laundry.data.model.DeliveryBaseResponse<List<com.example.bpp_laundry.data.model.DeliveryResponse>>>

    // Deliveries Fee API
    @GET("keamanan_informasi/database/deliveries/deliveries_fee.php")
    suspend fun getDeliveryFees(
        @Query("user_id") userId: Int? = null,
        @Query("id") id: Int? = null
    ): Response<com.example.bpp_laundry.data.model.DeliveryBaseResponse<List<com.example.bpp_laundry.data.model.DeliveryFeeItem>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/deliveries/deliveries_fee.php")
    suspend fun createDeliveryFee(
        @Body request: com.example.bpp_laundry.data.model.CreateDeliveryFeeRequest
    ): Response<com.example.bpp_laundry.data.model.DeliveryBaseResponse<com.example.bpp_laundry.data.model.DeliveryFeeItem>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/deliveries/deliveries_fee.php")
    suspend fun updateDeliveryFee(
        @Query("id") id: Int? = null,
        @Body request: com.example.bpp_laundry.data.model.UpdateDeliveryFeeRequest
    ): Response<com.example.bpp_laundry.data.model.DeliveryBaseResponse<com.example.bpp_laundry.data.model.DeliveryFeeItem>>

    // Business Address API
    @GET("keamanan_informasi/database/addresses/business_address.php")
    suspend fun getBusinessAddress(
        @Query("user_id") userId: Int? = null,
        @Query("id") id: Int? = null
    ): Response<com.example.bpp_laundry.data.model.BusinessAddressBaseResponse<List<com.example.bpp_laundry.data.model.BusinessAddressItem>>>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/addresses/business_address.php")
    suspend fun createBusinessAddress(
        @Body request: com.example.bpp_laundry.data.model.CreateBusinessAddressRequest
    ): Response<com.example.bpp_laundry.data.model.BusinessAddressBaseResponse<com.example.bpp_laundry.data.model.BusinessAddressItem>>

    @Headers("Content-Type: application/json")
    @PUT("keamanan_informasi/database/addresses/business_address.php")
    suspend fun updateBusinessAddress(
        @Query("id") id: Int? = null,
        @Body request: com.example.bpp_laundry.data.model.UpdateBusinessAddressRequest
    ): Response<com.example.bpp_laundry.data.model.BusinessAddressBaseResponse<com.example.bpp_laundry.data.model.BusinessAddressItem>>

    // WhatsApp Settings API
    @GET("keamanan_informasi/database/whatsapp/whatsapp_settings.php")
    suspend fun getWhatsAppSettings(
        @Query("action") action: String = "get"
    ): Response<WhatsAppSettingsResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/whatsapp/whatsapp_settings.php?action=connect")
    suspend fun connectWhatsApp(
        @Body request: WhatsAppConnectRequest
    ): Response<WhatsAppSettingsResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/whatsapp/whatsapp_settings.php?action=simulate")
    suspend fun simulateWhatsApp(
        @Body request: WhatsAppSimulateRequest
    ): Response<WhatsAppSimulateResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/whatsapp/whatsapp_settings.php?action=save")
    suspend fun saveWhatsAppSettings(
        @Body request: WhatsAppSaveRequest
    ): Response<WhatsAppSettingsResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/whatsapp/whatsapp_settings.php?action=send_nota")
    suspend fun sendWhatsAppNota(
        @Body request: WhatsAppSendNotaRequest
    ): Response<WhatsAppSimulateResponse>

    @Headers("Content-Type: application/json")
    @POST("keamanan_informasi/database/orders/doku_qris.php")
    suspend fun createDokuQris(
        @Body request: DokuQrisRequest
    ): Response<DokuQrisResponse>

    @GET("keamanan_informasi/database/addresses/addresses.php")
    suspend fun getCustomerAddresses(
        @retrofit2.http.Query("user_id") userId: Int,
        @retrofit2.http.Query("customer_id") customerId: Int
    ): Response<OrderBaseResponse<List<Map<String, Any>>>>
}
