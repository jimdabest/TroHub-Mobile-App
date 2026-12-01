package com.uth.trohub.ui.screens.tenantportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.InvoiceResponse
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.model.LinkTenantRequest
import com.uth.trohub.data.model.TenantContractResponse
import com.uth.trohub.data.network.RetrofitClient
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TenantPortalUiState(
    val isLoading: Boolean = false,
    val isLinking: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,

    // Hợp đồng & phòng đang thuê của khách
    val contracts: List<TenantContractResponse> = emptyList(),

    // Danh sách hóa đơn của khách
    val invoices: List<InvoiceSummaryResponse> = emptyList(),

    // Chi tiết hóa đơn được chọn
    val selectedInvoiceDetail: InvoiceResponse? = null,
    val isDetailLoading: Boolean = false
) {
    val isLinked: Boolean
        get() = contracts.isNotEmpty()

    val currentContract: TenantContractResponse?
        get() = contracts.firstOrNull()

    val unpaidInvoicesCount: Int
        get() = invoices.count { it.status != "PAID" }

    val totalUnpaidAmount: Double
        get() = invoices.filter { it.status != "PAID" }.sumOf { it.totalAmount - it.paidAmount }
}

class TenantPortalViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(TenantPortalUiState())
    val uiState: StateFlow<TenantPortalUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                kotlinx.coroutines.supervisorScope {
                    val contractDeferred = async {
                        try {
                            RetrofitClient.tenantPortalApi.getContracts()
                        } catch (e: Exception) {
                            null
                        }
                    }
                    val invoiceDeferred = async {
                        try {
                            RetrofitClient.tenantPortalApi.getInvoices()
                        } catch (e: Exception) {
                            null
                        }
                    }

                    val contractRes = contractDeferred.await()
                    val invoiceRes = invoiceDeferred.await()

                    val contractList = if (contractRes?.isSuccessful == true && contractRes.body()?.code == 1000) {
                        contractRes.body()?.result ?: emptyList()
                    } else emptyList()

                    val invoiceList = if (invoiceRes?.isSuccessful == true && invoiceRes.body()?.code == 1000) {
                        invoiceRes.body()?.result ?: emptyList()
                    } else emptyList()

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        contracts = contractList,
                        invoices = invoiceList
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Lỗi kết nối máy chủ: ${e.localizedMessage}"
                )
            }
        }
    }

    /**
     * Khách nhập mã mời từ chủ trọ để liên kết tài khoản với phòng
     */
    fun linkRoom(code: String, onResult: (Boolean) -> Unit) {
        val cleanCode = code.trim()
        if (cleanCode.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Vui lòng nhập mã mời liên kết")
            onResult(false)
            return
        }

        _uiState.value = _uiState.value.copy(isLinking = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.link(LinkTenantRequest(cleanCode))
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val result = res.body()?.result
                    _uiState.value = _uiState.value.copy(
                        isLinking = false,
                        successMessage = "Liên kết thành công phòng tại khu trọ: ${result?.propertyName}!"
                    )
                    loadData()
                    onResult(true)
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLinking = false,
                        errorMessage = "Mã mời không hợp lệ hoặc đã hết hạn (Mỗi mã chỉ dùng 1 lần)"
                    )
                    onResult(false)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLinking = false,
                    errorMessage = "Lỗi liên kết: ${e.localizedMessage}"
                )
                onResult(false)
            }
        }
    }

    /**
     * Tải chi tiết hóa đơn: hiển thị ngay lập tức từ tóm tắt và cập nhật chi tiết bảng kê từ Backend
     */
    fun loadInvoiceDetail(invoice: InvoiceSummaryResponse) {
        val initialDetail = InvoiceResponse(
            id = invoice.id,
            propertyId = invoice.propertyId,
            roomId = invoice.roomId,
            roomCode = invoice.roomCode,
            period = invoice.period,
            totalAmount = invoice.totalAmount,
            paidAmount = invoice.paidAmount,
            status = invoice.status,
            dueDate = invoice.dueDate
        )
        _uiState.value = _uiState.value.copy(
            selectedInvoiceDetail = initialDetail,
            isDetailLoading = true
        )

        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.getInvoiceDetail(invoice.id)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val fullDetail = res.body()?.result
                    if (fullDetail != null) {
                        _uiState.value = _uiState.value.copy(
                            selectedInvoiceDetail = fullDetail,
                            isDetailLoading = false
                        )
                    }
                }
            } catch (_: Exception) {
            } finally {
                _uiState.value = _uiState.value.copy(isDetailLoading = false)
            }
        }
    }

    fun loadInvoiceDetail(invoiceId: String) {
        val found = _uiState.value.invoices.find { it.id == invoiceId }
        if (found != null) {
            loadInvoiceDetail(found)
        } else {
            val initial = InvoiceResponse(id = invoiceId)
            _uiState.value = _uiState.value.copy(selectedInvoiceDetail = initial, isDetailLoading = true)
            viewModelScope.launch {
                try {
                    val res = RetrofitClient.tenantPortalApi.getInvoiceDetail(invoiceId)
                    if (res.isSuccessful && res.body()?.code == 1000) {
                        _uiState.value = _uiState.value.copy(
                            selectedInvoiceDetail = res.body()?.result,
                            isDetailLoading = false
                        )
                    }
                } catch (_: Exception) {
                } finally {
                    _uiState.value = _uiState.value.copy(isDetailLoading = false)
                }
            }
        }
    }

    fun dismissInvoiceDetail() {
        _uiState.value = _uiState.value.copy(selectedInvoiceDetail = null)
    }

    /**
     * Tạo đường dẫn thanh toán trực tuyến qua cổng VNPay Sandbox
     */
    fun createVnPayPayment(
        invoiceId: String,
        onError: ((String) -> Unit)? = null,
        onUrlReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.createVnPayUrl(invoiceId, com.uth.trohub.data.model.OnlinePaymentRequest())
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val url = res.body()?.result?.paymentUrl
                    if (!url.isNullOrBlank()) {
                        onUrlReady(url)
                    } else {
                        val msg = "Không tạo được link thanh toán VNPay"
                        _uiState.value = _uiState.value.copy(errorMessage = msg)
                        onError?.invoke(msg)
                    }
                } else {
                    val errorBody = try { res.errorBody()?.string() } catch (_: Exception) { null }
                    val msg = try {
                        val parsed = com.google.gson.JsonParser.parseString(errorBody).asJsonObject
                        parsed.get("message")?.asString ?: "Lỗi VNPay (${res.code()})"
                    } catch (_: Exception) {
                        res.body()?.message ?: "Lỗi máy chủ (${res.code()})"
                    }
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    onError?.invoke(msg)
                }
            } catch (e: Exception) {
                val msg = "Lỗi kết nối VNPay: ${e.localizedMessage}"
                _uiState.value = _uiState.value.copy(errorMessage = msg)
                onError?.invoke(msg)
            }
        }
    }

    /**
     * Tạo đường dẫn thanh toán trực tuyến qua Ví MoMo
     */
    fun createMomoPayment(
        invoiceId: String,
        onError: ((String) -> Unit)? = null,
        onUrlReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.createMomoUrl(invoiceId, com.uth.trohub.data.model.OnlinePaymentRequest())
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val url = res.body()?.result?.paymentUrl
                    if (!url.isNullOrBlank()) {
                        onUrlReady(url)
                    } else {
                        val msg = "Không tạo được link thanh toán MoMo"
                        _uiState.value = _uiState.value.copy(errorMessage = msg)
                        onError?.invoke(msg)
                    }
                } else {
                    val msg = res.body()?.message ?: "Lỗi tạo link MoMo (${res.code()})"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    onError?.invoke(msg)
                }
            } catch (e: Exception) {
                val msg = "Lỗi kết nối MoMo: ${e.localizedMessage}"
                _uiState.value = _uiState.value.copy(errorMessage = msg)
                onError?.invoke(msg)
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
