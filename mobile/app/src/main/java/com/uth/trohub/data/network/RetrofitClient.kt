package com.uth.trohub.data.network

import com.uth.trohub.data.local.TokenManager
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.NONE
        redactHeader("Authorization")
    }

    fun setHttpLogging(enabled: Boolean) {
        loggingInterceptor.level =
            if (enabled) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
    }

    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val token = TokenManager.getToken()
        val requestBuilder = originalRequest.newBuilder()

        if (!token.isNullOrBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        chain.proceed(requestBuilder.build())
    }


    private val hostSelectionInterceptor = Interceptor { chain ->
        var request = chain.request()
        val parsedTarget = TokenManager.getBaseUrl().toHttpUrlOrNull()

        if (parsedTarget != null) {
            val newUrl = request.url.newBuilder()
                .scheme(parsedTarget.scheme)
                .host(parsedTarget.host)
                .port(parsedTarget.port)
                .build()
            request = request.newBuilder().url(newUrl).build()
        }

        chain.proceed(request)
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor(hostSelectionInterceptor)
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    // Khởi tạo Retrofit
    val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(TokenManager.DEFAULT_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // Kết nối các Service API
    val authApi: AuthApiService by lazy {
        retrofit.create(AuthApiService::class.java)
    }

    val userApi: UserApiService by lazy {
        retrofit.create(UserApiService::class.java)
    }

    val propertyApi: PropertyApiService by lazy {
        retrofit.create(PropertyApiService::class.java)
    }

    val roomApi: RoomApiService by lazy {
        retrofit.create(RoomApiService::class.java)
    }

    val tenantApi: TenantApiService by lazy {
        retrofit.create(TenantApiService::class.java)
    }

    val contractApi: ContractApiService by lazy {
        retrofit.create(ContractApiService::class.java)
    }

    val servicePriceApi: ServicePriceApiService by lazy {
        retrofit.create(ServicePriceApiService::class.java)
    }

    val invoiceApi: InvoiceApiService by lazy {
        retrofit.create(InvoiceApiService::class.java)
    }

    val meterReadingApi: MeterReadingApiService by lazy {
        retrofit.create(MeterReadingApiService::class.java)
    }

    val paymentApi: PaymentApiService by lazy {
        retrofit.create(PaymentApiService::class.java)
    }

    val revenueReportApi: RevenueReportApiService by lazy {
        retrofit.create(RevenueReportApiService::class.java)
    }

    val tenantPortalApi: TenantPortalApiService by lazy {
        retrofit.create(TenantPortalApiService::class.java)
    }
}