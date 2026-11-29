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
                val contractDeferred = async { RetrofitClient.tenantPortalApi.getContracts() }
                val invoiceDeferred = async { RetrofitClient.tenantPortalApi.getInvoices() }

                val contractRes = contractDeferred.await()
                val invoiceRes = invoiceDeferred.await()

                val contractList = if (contractRes.isSuccessful && contractRes.body()?.code == 1000) {
                    contractRes.body()?.result ?: emptyList()
                } else emptyList()

                val invoiceList = if (invoiceRes.isSuccessful && invoiceRes.body()?.code == 1000) {
                    invoiceRes.body()?.result ?: emptyList()
                } else emptyList()

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    contracts = contractList,
                    invoices = invoiceList
                )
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
     * Tải chi tiết hóa đơn cụ thể (tiền phòng, số điện, số nước, phụ phí)
     */
    fun loadInvoiceDetail(invoiceId: String) {
        _uiState.value = _uiState.value.copy(isDetailLoading = true)
        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.getInvoiceDetail(invoiceId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    _uiState.value = _uiState.value.copy(
                        selectedInvoiceDetail = res.body()?.result,
                        isDetailLoading = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isDetailLoading = false,
                        errorMessage = "Không thể tải chi tiết hóa đơn"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isDetailLoading = false,
                    errorMessage = "Lỗi: ${e.localizedMessage}"
                )
            }
        }
    }

    fun dismissInvoiceDetail() {
        _uiState.value = _uiState.value.copy(selectedInvoiceDetail = null)
    }

    /**
     * Tạo đường dẫn thanh toán trực tuyến qua cổng VNPay Sandbox
     */
    fun createVnPayPayment(invoiceId: String, onUrlReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val res = RetrofitClient.tenantPortalApi.createVnPayUrl(invoiceId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val url = res.body()?.result?.paymentUrl
                    if (!url.isNullOrBlank()) {
                        onUrlReady(url)
                    } else {
                        _uiState.value = _uiState.value.copy(errorMessage = "Không tạo được link VNPay")
                    }
                } else {
                    _uiState.value = _uiState.value.copy(errorMessage = "Lỗi VNPay: ${res.body()?.message ?: res.code()}")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi kết nối VNPay: ${e.localizedMessage}")
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
