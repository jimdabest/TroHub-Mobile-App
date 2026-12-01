package com.uth.trohub.ui.screens.invoices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.ContractResponse
import com.uth.trohub.data.model.InvoiceGenerationRequest
import com.uth.trohub.data.model.InvoiceItemResponse
import com.uth.trohub.data.model.InvoiceResponse
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.model.MeterReadingResponse
import com.uth.trohub.data.model.PaymentRequest
import com.uth.trohub.data.model.PropertyResponse
import com.uth.trohub.data.model.ServicePriceRequest
import com.uth.trohub.data.model.ServicePriceResponse
import com.uth.trohub.data.network.RetrofitClient
import com.uth.trohub.data.repository.RepositoryProvider
import com.uth.trohub.data.repository.toUserFriendlyMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Model UI biểu diễn thông tin chi tiết một hóa đơn tiền phòng & dịch vụ
 */
data class InvoiceItemUiModel(
    val id: String,
    val roomId: String? = null,
    val contractId: String = "",
    val roomCode: String,
    val tenantName: String,
    val tenantPhone: String? = null,
    val period: String, // Ví dụ: "Tháng 11/2026"
    val roomRent: Double, // Tiền thuê phòng cơ bản

    // Chỉ số & Tiền điện
    val electricOld: Double = 0.0,
    val electricNew: Double = 0.0,
    val electricUnitPrice: Double = 3500.0,

    // Chỉ số & Tiền nước
    val waterOld: Double = 0.0,
    val waterNew: Double = 0.0,
    val waterUnitPrice: Double = 20000.0,

    // Các dịch vụ cố định khác (Rác, Wifi, Vệ sinh...)
    val otherServicesAmount: Double = 0.0,

    // Trạng thái thanh toán
    val isPaid: Boolean = false,
    val note: String? = null,

    // Dữ liệu từ Backend nếu có
    val realInvoiceId: String? = null,
    val totalBackendAmount: Double? = null,
    val items: List<InvoiceItemResponse> = emptyList()
) {
    // Số điện tiêu thụ thực tế
    val electricUsage: Double
        get() = (electricNew - electricOld).coerceAtLeast(0.0)

    // Tiền điện thành tiền
    val electricAmount: Double
        get() = electricUsage * electricUnitPrice

    // Số nước tiêu thụ thực tế
    val waterUsage: Double
        get() = (waterNew - waterOld).coerceAtLeast(0.0)

    // Tiền nước thành tiền
    val waterAmount: Double
        get() = waterUsage * waterUnitPrice

    // Tổng tiền thanh toán: Ưu tiên lấy từ Backend totalBackendAmount nếu có, ngược lại tính tổng các thành phần
    val totalAmount: Double
        get() = totalBackendAmount ?: (roomRent + electricAmount + waterAmount + otherServicesAmount)
}

/**
 * State chứa toàn bộ dữ liệu hiển thị của màn hình Hóa đơn & Thu tiền
 */
data class InvoiceUiState(
    val isLoading: Boolean = false,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,

    // Lọc theo Nhà trọ
    val properties: List<PropertyResponse> = emptyList(),
    val selectedProperty: PropertyResponse? = null,

    // Lọc theo Tháng / Năm
    val selectedMonth: Int = LocalDate.now().monthValue,
    val selectedYear: Int = LocalDate.now().year,

    // Lọc theo Trạng thái (ALL: Tất cả, UNPAID: Chờ thanh toán, PAID: Đã thu)
    val statusFilter: String = "ALL",

    // Danh sách hóa đơn
    val invoices: List<InvoiceItemUiModel> = emptyList(),

    // Chi tiết hóa đơn được chọn từ backend
    val selectedInvoiceDetail: InvoiceResponse? = null,
    val selectedInvoicePayments: List<com.uth.trohub.data.model.PaymentResponse> = emptyList(),

    // Biểu giá dịch vụ hiện hành của nhà trọ
    val servicePrices: List<ServicePriceResponse> = emptyList(),

    // Thông tin tài khoản ngân hàng để tạo mã VietQR
    val bankName: String = "MB",
    val bankAccount: String = "0838337115",
    val accountOwner: String = "Pham Nguyen"
) {
    // Tổng số tiền dự kiến cần thu trong kỳ
    val totalExpectedRevenue: Double
        get() = invoices.sumOf { it.totalAmount }

    // Tổng số tiền thực tế đã thu
    val totalCollectedRevenue: Double
        get() = invoices.filter { it.isPaid }.sumOf { it.totalAmount }

    // Số lượng phòng đã hoàn tất thu tiền
    val paidCount: Int
        get() = invoices.count { it.isPaid }
}

class InvoiceViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(InvoiceUiState())
    val uiState: StateFlow<InvoiceUiState> = _uiState.asStateFlow()
    private var lastLoadTime: Long = 0

    init {
        loadData()
    }

    private fun buildUiInvoices(
        rawInvoices: List<InvoiceSummaryResponse>,
        contracts: List<ContractResponse>,
        services: List<ServicePriceResponse>,
        periodReadings: List<MeterReadingResponse>,
        periodDisplay: String,
        year: Int,
        month: Int
    ): List<InvoiceItemUiModel> {
        val electricService = services.find { it.active && (it.type == "ELECTRIC" || it.name.contains("Điện", true)) }
        val waterService = services.find { it.active && (it.type == "WATER" || it.name.contains("Nước", true)) }
        val electricPrice = electricService?.unitPrice ?: 3500.0
        val waterPrice = waterService?.unitPrice ?: 20000.0

        val readingsByRoom = periodReadings.groupBy { it.roomId }
        val invoicedRoomIds = rawInvoices.mapNotNull { it.roomId }.toSet()

        val realMappedInvoices = rawInvoices.map { inv ->
            val matchedContract = contracts.find { it.roomId == inv.roomId }
            val roomMeters = inv.roomId?.let { readingsByRoom[it] }.orEmpty()
            val elecM = roomMeters.find { it.servicePriceId == electricService?.id || it.serviceName?.contains("Điện", true) == true }
            val waterM = roomMeters.find { it.servicePriceId == waterService?.id || it.serviceName?.contains("Nước", true) == true }

            InvoiceItemUiModel(
                id = inv.id,
                realInvoiceId = inv.id,
                roomId = inv.roomId,
                contractId = matchedContract?.id ?: "",
                roomCode = inv.roomCode ?: "Phòng",
                tenantName = inv.tenantName ?: matchedContract?.tenantName ?: "Khách thuê",
                tenantPhone = matchedContract?.note,
                period = periodDisplay,
                roomRent = inv.totalAmount,
                electricOld = elecM?.previousValue ?: 0.0,
                electricNew = elecM?.currentValue ?: 0.0,
                electricUnitPrice = electricPrice,
                waterOld = waterM?.previousValue ?: 0.0,
                waterNew = waterM?.currentValue ?: 0.0,
                waterUnitPrice = waterPrice,
                totalBackendAmount = inv.totalAmount,
                isPaid = inv.status == "PAID",
                note = inv.dueDate?.let { "Hạn nộp: $it" }
            )
        }

        val fixedTotal = services.filter { it.active && it.type == "FIXED" }.sumOf { it.unitPrice }
        val perPersonUnitTotal = services.filter { it.active && it.type == "PER_PERSON" }.sumOf { it.unitPrice }
        val periodEndStr = LocalDate.of(year, month, 1).plusMonths(1).minusDays(1).toString()

        val pendingInvoices = contracts
            .filter { c -> !invoicedRoomIds.contains(c.roomId) && c.startDate <= periodEndStr }
            .mapIndexed { index, contract ->
                val roomMeters = readingsByRoom[contract.roomId].orEmpty()
                val elecM = roomMeters.find { it.servicePriceId == electricService?.id || it.serviceName?.contains("Điện", true) == true }
                val waterM = roomMeters.find { it.servicePriceId == waterService?.id || it.serviceName?.contains("Nước", true) == true }
                val occupants = (contract.occupants ?: 1).coerceAtLeast(1)
                val otherAmt = fixedTotal + (perPersonUnitTotal * occupants)

                InvoiceItemUiModel(
                    id = "PENDING-${contract.id.take(8)}",
                    roomId = contract.roomId,
                    contractId = contract.id,
                    roomCode = contract.roomCode ?: "P${101 + index}",
                    tenantName = contract.tenantName ?: "Khách thuê",
                    period = periodDisplay,
                    roomRent = contract.monthlyRent ?: 3000000.0,
                    electricOld = elecM?.previousValue ?: 0.0,
                    electricNew = elecM?.currentValue ?: 0.0,
                    electricUnitPrice = electricPrice,
                    waterOld = waterM?.previousValue ?: 0.0,
                    waterNew = waterM?.currentValue ?: 0.0,
                    waterUnitPrice = waterPrice,
                    otherServicesAmount = otherAmt,
                    isPaid = false,
                    note = "Chưa phát hành hóa đơn"
                )
            }

        return (realMappedInvoices + pendingInvoices).sortedBy { it.roomCode }
    }

    /**
     * Tải dữ liệu hóa đơn, nhà trọ và biểu giá dịch vụ (Ưu tiên SQLite Cache trước, sau đó làm mới từ Backend).
     */
    fun loadData(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && _uiState.value.invoices.isNotEmpty() && (now - lastLoadTime) < 15_000) {
            return
        }

        viewModelScope.launch {
            val year = _uiState.value.selectedYear
            val month = _uiState.value.selectedMonth
            val periodApiFormat = String.format("%04d-%02d-01", year, month)
            val periodPrefix = periodApiFormat.take(7)
            val periodDisplay = "Tháng $month/$year"

            // 1. Nạp tức thì từ SQLite Local Cache (< 20ms) tránh hiện 0 ₫ khi đang tải
            val cachedProps = try { RepositoryProvider.propertyRepository.getCachedProperties() } catch (_: Exception) { emptyList() }
            val savedPropId = TokenManager.getActivePropertyId()
            val cachedActive = _uiState.value.selectedProperty ?: cachedProps.find { it.id == savedPropId } ?: cachedProps.firstOrNull()

            var hasCacheForPeriod = false
            if (cachedActive != null) {
                val cachedInvoices = try {
                    RepositoryProvider.invoiceRepository.getCachedInvoices(cachedActive.id)
                        .filter { it.period.startsWith(periodPrefix) }
                } catch (_: Exception) { emptyList() }
                val cachedServices = try { RepositoryProvider.servicePriceRepository.getCachedServices(cachedActive.id) } catch (_: Exception) { emptyList() }
                val cachedContracts = try { RepositoryProvider.contractRepository.getCachedContracts(cachedActive.id) } catch (_: Exception) { emptyList() }

                if (cachedInvoices.isNotEmpty() || cachedContracts.isNotEmpty()) {
                    hasCacheForPeriod = true
                    val cachedMapped = buildUiInvoices(
                        rawInvoices = cachedInvoices,
                        contracts = cachedContracts,
                        services = cachedServices,
                        periodReadings = emptyList(),
                        periodDisplay = periodDisplay,
                        year = year,
                        month = month
                    )
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        properties = cachedProps.ifEmpty { _uiState.value.properties },
                        selectedProperty = cachedActive,
                        invoices = cachedMapped,
                        servicePrices = cachedServices.ifEmpty { _uiState.value.servicePrices },
                        bankName = cachedActive.bankName ?: TokenManager.getBankName() ?: "MB",
                        bankAccount = cachedActive.bankAccountNumber ?: TokenManager.getBankAccount() ?: "0838337115",
                        accountOwner = cachedActive.bankAccountHolder ?: "Pham Nguyen"
                    )
                }
            }

            if (!hasCacheForPeriod && _uiState.value.invoices.isEmpty()) {
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            }

            // 2. Làm mới từ Backend
            try {
                val propResult = RepositoryProvider.propertyRepository.refreshProperties()
                val propertyList = propResult.getOrNull() ?: cachedProps
                val activeProp = propertyList.find { it.id == savedPropId } ?: propertyList.firstOrNull()

                val savedBank = activeProp?.bankName ?: TokenManager.getBankName() ?: "MB"
                val savedAcc = activeProp?.bankAccountNumber ?: TokenManager.getBankAccount() ?: "0838337115"
                val savedOwner = activeProp?.bankAccountHolder ?: "Pham Nguyen"

                if (activeProp != null) {
                    TokenManager.saveActiveProperty(activeProp.id, activeProp.name)

                    val invoiceDeferred = async { RepositoryProvider.invoiceRepository.refreshInvoices(activeProp.id, periodApiFormat) }
                    val serviceDeferred = async { RepositoryProvider.servicePriceRepository.refreshServices(activeProp.id) }
                    val contractDeferred = async { RepositoryProvider.contractRepository.refreshContracts(activeProp.id) }
                    val meterDeferred = async {
                        try {
                            RetrofitClient.meterReadingApi.listByPeriod(activeProp.id, periodApiFormat)
                        } catch (_: Exception) { null }
                    }

                    val invoiceRes = invoiceDeferred.await()
                    val serviceRes = serviceDeferred.await()
                    val contractRes = contractDeferred.await()
                    val meterRes = meterDeferred.await()

                    val rawInvoices = invoiceRes.getOrNull()
                        ?: RepositoryProvider.invoiceRepository.getCachedInvoices(activeProp.id).filter { it.period.startsWith(periodPrefix) }
                    val services = serviceRes.getOrNull()
                        ?: RepositoryProvider.servicePriceRepository.getCachedServices(activeProp.id)
                    val contracts = contractRes.getOrNull()
                        ?: RepositoryProvider.contractRepository.getCachedContracts(activeProp.id)
                    val periodReadings = if (meterRes?.isSuccessful == true && meterRes.body()?.code == 1000) {
                        meterRes.body()?.result ?: emptyList()
                    } else emptyList()

                    val mappedInvoices = buildUiInvoices(
                        rawInvoices = rawInvoices,
                        contracts = contracts,
                        services = services,
                        periodReadings = periodReadings,
                        periodDisplay = periodDisplay,
                        year = year,
                        month = month
                    )

                    lastLoadTime = System.currentTimeMillis()
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        properties = propertyList,
                        selectedProperty = activeProp,
                        invoices = mappedInvoices,
                        servicePrices = services,
                        bankName = savedBank,
                        bankAccount = savedAcc,
                        accountOwner = savedOwner
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        properties = propertyList,
                        selectedProperty = null,
                        invoices = emptyList(),
                        bankName = savedBank,
                        bankAccount = savedAcc,
                        accountOwner = savedOwner,
                        errorMessage = if (propertyList.isEmpty()) "Không tìm thấy khu trọ nào thuộc quyền quản lý của bạn" else null
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = if (_uiState.value.invoices.isEmpty()) e.toUserFriendlyMessage("Lỗi nạp dữ liệu hóa đơn") else null
                )
            }
        }
    }

    /**
     * Tự động sinh hóa đơn cho cả nhà trọ (hoặc các phòng cụ thể) trong kỳ được chọn
     * (POST /properties/{id}/invoices/generate)
     */
    fun generateInvoices(
        dueDate: String? = null,
        roomIds: List<String>? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId()
        if (propId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Vui lòng chọn nhà trọ trước khi tạo hóa đơn")
            onComplete?.invoke(false)
            return
        }

        val period = String.format("%04d-%02d-01", _uiState.value.selectedYear, _uiState.value.selectedMonth)
        val effectiveDueDate = dueDate ?: try {
            LocalDate.parse(period).plusDays(14).toString()
        } catch (_: Exception) {
            null
        }
        _uiState.value = _uiState.value.copy(isGenerating = true, errorMessage = null, successMessage = null)

        viewModelScope.launch {
            try {
                val req = InvoiceGenerationRequest(period = period, roomIds = roomIds, dueDate = effectiveDueDate)
                val res = RetrofitClient.invoiceApi.generate(propId, req)

                if (res.isSuccessful && res.body()?.code == 1000) {
                    val result = res.body()?.result
                    val createdCount = result?.created?.size ?: 0
                    val skippedList = result?.skipped ?: emptyList()
                    val skipSummary = if (skippedList.isNotEmpty()) {
                        " (Bỏ qua ${skippedList.size} phòng: " + skippedList.joinToString(", ") { s ->
                            val rCode = s.roomCode ?: "P"
                            val reasonText = when (s.reason) {
                                "MISSING_METER_READING" -> "chưa ghi điện nước"
                                "ALREADY_INVOICED" -> "đã lập hóa đơn"
                                "NO_ACTIVE_CONTRACT" -> "không có hợp đồng"
                                else -> s.detail ?: s.reason ?: ""
                            }
                            "$rCode ($reasonText)"
                        } + ")"
                    } else ""

                    if (createdCount > 0) {
                        _uiState.value = _uiState.value.copy(
                            isGenerating = false,
                            successMessage = "Đã tạo thành công $createdCount hóa đơn mới!$skipSummary"
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isGenerating = false,
                            errorMessage = "Không có hóa đơn mới nào được tạo.$skipSummary"
                        )
                    }
                    loadData(force = true)
                    onComplete?.invoke(createdCount > 0)
                } else {
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        errorMessage = "Tạo hóa đơn thất bại: ${res.body()?.message ?: res.code()}"
                    )
                    onComplete?.invoke(false)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    errorMessage = "Lỗi kết nối khi tạo hóa đơn: ${e.localizedMessage}"
                )
                onComplete?.invoke(false)
            }
        }
    }

    /**
     * Xác nhận thu tiền hóa đơn (Ghi nhận thanh toán qua API hoặc cập nhật UI)
     */
    fun confirmPayment(invoiceId: String, amount: Double? = null, method: String = "CASH") {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId()
        val invoice = _uiState.value.invoices.find { it.id == invoiceId || it.realInvoiceId == invoiceId }
        val payAmount = amount ?: invoice?.totalAmount ?: 0.0

        if (invoice?.realInvoiceId == null) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Phòng này chưa phát hành hóa đơn. Vui lòng bấm Lập HĐ trước khi xác nhận thu tiền."
            )
            return
        }

        if (!propId.isNullOrBlank()) {
            viewModelScope.launch {
                try {
                    val req = PaymentRequest(amount = payAmount, method = method, note = "Thu tiền mặt trực tiếp")
                    val res = RetrofitClient.paymentApi.create(propId, invoice.realInvoiceId, req)

                    if (res.isSuccessful && res.body()?.code == 1000) {
                        _uiState.value = _uiState.value.copy(
                            successMessage = "Đã ghi nhận thanh toán thành công!"
                        )
                        loadData(force = true)
                        return@launch
                    } else {
                        _uiState.value = _uiState.value.copy(
                            errorMessage = "Xác nhận thanh toán thất bại: ${res.body()?.message ?: res.code()}"
                        )
                        return@launch
                    }
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Lỗi kết nối khi ghi nhận thanh toán: ${e.localizedMessage}"
                    )
                    return@launch
                }
            }
        }
    }

    /**
     * Tải chi tiết đầy đủ của hóa đơn từ Backend (GET /properties/{id}/invoices/{invoiceId})
     * để lấy bảng kê items thực tế (tiền phòng ngày lẻ, điện, nước...)
     */
    fun loadInvoiceDetail(invoiceId: String) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId()
        val invoice = _uiState.value.invoices.find { it.id == invoiceId }
        val realId = invoice?.realInvoiceId ?: invoiceId
        if (!propId.isNullOrBlank() && !realId.startsWith("PENDING-") && !realId.startsWith("INV-")) {
            viewModelScope.launch {
                try {
                    val detailDeferred = async { RetrofitClient.invoiceApi.get(propId, realId) }
                    val paymentDeferred = async { RetrofitClient.paymentApi.list(propId, realId) }

                    val res = detailDeferred.await()
                    val pRes = paymentDeferred.await()

                    val detail = if (res.isSuccessful && res.body()?.code == 1000) res.body()?.result else null
                    val payments = if (pRes.isSuccessful && pRes.body()?.code == 1000) pRes.body()?.result ?: emptyList() else emptyList()

                    _uiState.value = _uiState.value.copy(
                        selectedInvoiceDetail = detail,
                        selectedInvoicePayments = payments
                    )
                } catch (_: Exception) {}
            }
        }
    }

    fun dismissInvoiceDetail() {
        _uiState.value = _uiState.value.copy(selectedInvoiceDetail = null, selectedInvoicePayments = emptyList())
    }

    fun addInvoiceItem(invoiceId: String, description: String, quantity: Double, unitPrice: Double) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val req = com.uth.trohub.data.model.InvoiceItemRequest(
                    description = description.trim(),
                    quantity = quantity,
                    unitPrice = unitPrice
                )
                val res = RetrofitClient.invoiceApi.addItem(propId, invoiceId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    _uiState.value = _uiState.value.copy(
                        selectedInvoiceDetail = res.body()?.result,
                        successMessage = "Đã thêm khoản phát sinh/giảm giá"
                    )
                    loadData(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(errorMessage = "Thêm phát sinh thất bại")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun removeInvoiceItem(invoiceId: String, itemId: String) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val res = RetrofitClient.invoiceApi.removeItem(propId, invoiceId, itemId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    _uiState.value = _uiState.value.copy(
                        selectedInvoiceDetail = res.body()?.result,
                        successMessage = "Đã xóa khoản phát sinh"
                    )
                    loadData(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(errorMessage = "Không thể xóa khoản này (chỉ xóa được khoản thủ công)")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun voidPayment(invoiceId: String, paymentId: String) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val res = RetrofitClient.paymentApi.void(propId, invoiceId, paymentId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadInvoiceDetail(invoiceId)
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(successMessage = "Đã hủy giao dịch thanh toán thủ công")
                } else {
                    _uiState.value = _uiState.value.copy(errorMessage = "Không thể hủy khoản thanh toán này (hoặc khoản trực tuyến)")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Xóa hóa đơn (DELETE /properties/{id}/invoices/{invoiceId})
     */
    fun deleteInvoice(invoiceId: String) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId()
        val invoice = _uiState.value.invoices.find { it.id == invoiceId }
        val realId = invoice?.realInvoiceId ?: invoiceId

        if (!propId.isNullOrBlank() && !realId.startsWith("PENDING-") && !realId.startsWith("INV-")) {
            viewModelScope.launch {
                try {
                    val res = RetrofitClient.invoiceApi.delete(propId, realId)
                    if (res.isSuccessful) {
                        loadData(force = true)
                        _uiState.value = _uiState.value.copy(successMessage = "Đã xóa hóa đơn!")
                        return@launch
                    }
                } catch (_: Exception) {}
            }
        }

        // Fallback xóa trên UI
        _uiState.value = _uiState.value.copy(
            invoices = _uiState.value.invoices.filterNot { it.id == invoiceId },
            successMessage = "Đã xóa hóa đơn khỏi danh sách!"
        )
    }

    /**
     * Chọn nhà trọ từ Dropdown Menu
     */
    fun selectProperty(property: PropertyResponse) {
        TokenManager.saveActiveProperty(property.id, property.name)
        _uiState.value = _uiState.value.copy(
            selectedProperty = property,
            invoices = emptyList(),
            isLoading = true
        )
        loadData(force = true)
    }

    /**
     * Chọn Tháng & Năm (Month Picker)
     */
    fun selectMonthYear(month: Int, year: Int) {
        _uiState.value = _uiState.value.copy(
            selectedMonth = month,
            selectedYear = year,
            invoices = emptyList(),
            isLoading = true
        )
        loadData(force = true)
    }

    /**
     * Lọc trạng thái hóa đơn (ALL, UNPAID, PAID)
     */
    fun setStatusFilter(filter: String) {
        _uiState.value = _uiState.value.copy(statusFilter = filter)
    }

    /**
     * Cập nhật chỉ số mới từ màn hình Ghi điện nước
     */
    fun updateMeterReading(roomCode: String, newElectric: Double, newWater: Double) {
        val updated = _uiState.value.invoices.map { invoice ->
            if (invoice.roomCode == roomCode) {
                invoice.copy(
                    electricNew = newElectric,
                    waterNew = newWater
                )
            } else invoice
        }
        _uiState.value = _uiState.value.copy(
            invoices = updated,
            successMessage = "Đã cập nhật chỉ số điện nước phòng $roomCode"
        )
    }

    /**
     * Cập nhật biểu giá dịch vụ
     */
    fun updateServicePrice(serviceId: String, name: String, type: String, unit: String, newPrice: Double) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId()
        if (propId.isNullOrBlank()) return

        viewModelScope.launch {
            try {
                val req = ServicePriceRequest(
                    name = name,
                    type = type,
                    unit = unit,
                    unitPrice = newPrice
                )
                val res = RetrofitClient.servicePriceApi.update(propId, serviceId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(successMessage = "Cập nhật biểu giá thành công!")
                } else {
                    val localUpdated = _uiState.value.servicePrices.map {
                        if (it.id == serviceId) it.copy(unitPrice = newPrice, unit = unit) else it
                    }
                    _uiState.value = _uiState.value.copy(
                        servicePrices = localUpdated,
                        successMessage = "Đã cập nhật biểu giá dịch vụ!"
                    )
                }
            } catch (_: Exception) {
                val localUpdated = _uiState.value.servicePrices.map {
                    if (it.id == serviceId) it.copy(unitPrice = newPrice, unit = unit) else it
                }
                _uiState.value = _uiState.value.copy(
                    servicePrices = localUpdated,
                    successMessage = "Đã cập nhật biểu giá dịch vụ!"
                )
            }
        }
    }

    fun addServicePrice(name: String, type: String, unit: String?, unitPrice: Double) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId() ?: return
        val resolvedUnit = if (!unit.isNullOrBlank()) unit.trim() else when (type) {
            "ELECTRIC" -> "kWh"
            "WATER" -> "m³"
            "PER_PERSON" -> "người"
            else -> "tháng"
        }
        viewModelScope.launch {
            try {
                val req = ServicePriceRequest(name = name.trim(), type = type, unit = resolvedUnit, unitPrice = unitPrice)
                val res = RetrofitClient.servicePriceApi.create(propId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(successMessage = "Thêm dịch vụ thành công!")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun deleteServicePrice(serviceId: String) {
        val propId = _uiState.value.selectedProperty?.id ?: TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val res = RetrofitClient.servicePriceApi.delete(propId, serviceId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(successMessage = "Đã xóa dịch vụ!")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    private fun getMockInvoices(period: String, electricPrice: Double, waterPrice: Double): List<InvoiceItemUiModel> {
        return listOf(
            InvoiceItemUiModel(
                id = "INV-001",
                contractId = "mock-c1",
                roomCode = "101",
                tenantName = "Nguyễn Văn An",
                tenantPhone = "0909123456",
                period = period,
                roomRent = 3000000.0,
                electricOld = 120.0,
                electricNew = 168.0,
                electricUnitPrice = electricPrice,
                waterOld = 40.0,
                waterNew = 46.0,
                waterUnitPrice = waterPrice,
                otherServicesAmount = 80000.0,
                isPaid = false
            ),
            InvoiceItemUiModel(
                id = "INV-002",
                contractId = "mock-c2",
                roomCode = "102",
                tenantName = "Trần Thị Bích",
                tenantPhone = "0918765432",
                period = period,
                roomRent = 3500000.0,
                electricOld = 210.0,
                electricNew = 275.0,
                electricUnitPrice = electricPrice,
                waterOld = 65.0,
                waterNew = 73.0,
                waterUnitPrice = waterPrice,
                otherServicesAmount = 100000.0,
                isPaid = true
            ),
            InvoiceItemUiModel(
                id = "INV-003",
                contractId = "mock-c3",
                roomCode = "201",
                tenantName = "Lê Hoàng Thuận",
                tenantPhone = "0987112233",
                period = period,
                roomRent = 4000000.0,
                electricOld = 340.0,
                electricNew = 410.0,
                electricUnitPrice = electricPrice,
                waterOld = 88.0,
                waterNew = 97.0,
                waterUnitPrice = waterPrice,
                otherServicesAmount = 120000.0,
                isPaid = false
            )
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
