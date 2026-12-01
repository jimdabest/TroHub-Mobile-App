package com.uth.trohub.data.network

import com.uth.trohub.data.model.ApiResponse
import com.uth.trohub.data.model.InvoiceResponse
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.model.LinkTenantRequest
import com.uth.trohub.data.model.LinkedTenantResponse
import com.uth.trohub.data.model.OnlinePaymentRequest
import com.uth.trohub.data.model.OnlinePaymentResponse
import com.uth.trohub.data.model.PaymentResponse
import com.uth.trohub.data.model.TenantContractResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface TenantPortalApiService {

    @GET("tenant-portal/contracts")
    suspend fun getContracts(): Response<ApiResponse<List<TenantContractResponse>>>

    @GET("tenant-portal/invoices")
    suspend fun getInvoices(
        @Query("period") period: String? = null,
        @Query("status") status: String = "ALL"
    ): Response<ApiResponse<List<InvoiceSummaryResponse>>>

    @GET("tenant-portal/invoices/{invoiceId}")
    suspend fun getInvoiceDetail(
        @Path("invoiceId") invoiceId: String
    ): Response<ApiResponse<InvoiceResponse>>

    @GET("tenant-portal/invoices/{invoiceId}/payments")
    suspend fun getPayments(
        @Path("invoiceId") invoiceId: String
    ): Response<ApiResponse<List<PaymentResponse>>>

    @POST("tenant-portal/invoices/{invoiceId}/vnpay/create-url")
    suspend fun createVnPayUrl(
        @Path("invoiceId") invoiceId: String,
        @Body request: OnlinePaymentRequest = OnlinePaymentRequest()
    ): Response<ApiResponse<OnlinePaymentResponse>>

    @POST("tenant-portal/invoices/{invoiceId}/momo/create-url")
    suspend fun createMomoUrl(
        @Path("invoiceId") invoiceId: String,
        @Body request: OnlinePaymentRequest = OnlinePaymentRequest()
    ): Response<ApiResponse<OnlinePaymentResponse>>

    @POST("tenant-portal/link")
    suspend fun link(
        @Body request: LinkTenantRequest
    ): Response<ApiResponse<LinkedTenantResponse>>
}
