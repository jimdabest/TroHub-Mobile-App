package com.uth.trohub.ui.screens.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.ContractResponse
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.model.MonthlyRevenueSummary
import com.uth.trohub.data.network.RetrofitClient
import com.uth.trohub.data.repository.RepositoryProvider
import com.uth.trohub.data.repository.toUserFriendlyMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RevenueReportUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val propertyName: String = "",
    val totalMonthlyRevenue: Double = 0.0,
    val totalDeposit: Double = 0.0,
    val totalRooms: Int = 0,
    val occupiedRooms: Int = 0,
    val occupancyRate: Int = 0,
    val activeContracts: List<ContractResponse> = emptyList(),

    // Dữ liệu báo cáo doanh thu từ API
    val monthlyData: List<MonthlyRevenueSummary> = emptyList(),
    val grandTotal: Double = 0.0,
    val grandPaid: Double = 0.0,
    val grandUnpaid: Double = 0.0
)

class RevenueReportViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RevenueReportUiState())
    val uiState: StateFlow<RevenueReportUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        val propertyId = TokenManager.getActivePropertyId()
        val propertyName = TokenManager.getActivePropertyName() ?: "Nhà trọ"

        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Vui lòng chọn hoặc tạo nhà trọ trước"
            )
            return
        }

        viewModelScope.launch {
            // 1. Nạp tức thì từ Local Cache (< 20ms) tránh hiện 0 ₫
            val cachedRooms = try { RepositoryProvider.roomRepository.getCachedRooms(propertyId) } catch (_: Exception) { emptyList() }
            val cachedContracts = try { RepositoryProvider.contractRepository.getCachedContracts(propertyId) } catch (_: Exception) { emptyList() }
            val cachedInvoices = try { RepositoryProvider.invoiceRepository.getCachedInvoices(propertyId) } catch (_: Exception) { emptyList() }

            val now = LocalDate.now()
            val cachedMonthly = buildMonthlySummariesFromInvoices(cachedInvoices, now)

            if (cachedRooms.isNotEmpty() || cachedContracts.isNotEmpty() || cachedInvoices.isNotEmpty()) {
                val cTotal = cachedRooms.size
                val cOccupied = cachedRooms.count { it.status == "OCCUPIED" }
                val cRate = if (cTotal > 0) (cOccupied * 100) / cTotal else 0
                val cMonthly = cachedContracts.sumOf { it.monthlyRent ?: 0.0 }
                val cDeposit = cachedContracts.sumOf { it.deposit ?: 0.0 }
                val cPaid = cachedMonthly.sumOf { it.totalPaid }
                val cGrandTotal = cachedMonthly.sumOf { it.totalRevenue }.takeIf { it > 0 } ?: cMonthly

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    propertyName = propertyName,
                    totalMonthlyRevenue = cMonthly,
                    totalDeposit = cDeposit,
                    totalRooms = cTotal,
                    occupiedRooms = cOccupied,
                    occupancyRate = cRate,
                    activeContracts = cachedContracts,
                    monthlyData = cachedMonthly,
                    grandTotal = cGrandTotal,
                    grandPaid = cPaid,
                    grandUnpaid = (cGrandTotal - cPaid).coerceAtLeast(0.0)
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = true,
                    errorMessage = null,
                    propertyName = propertyName
                )
            }

            // 2. Làm mới song song từ API
            try {
                val fromStr = now.minusMonths(5).withDayOfMonth(1).toString()
                val toStr = now.withDayOfMonth(1).toString()

                val reportDeferred = async {
                    try {
                        RetrofitClient.revenueReportApi.revenue(propertyId, from = fromStr, to = toStr)
                    } catch (_: Exception) { null }
                }
                val contractDeferred = async { RepositoryProvider.contractRepository.refreshContracts(propertyId) }
                val roomDeferred = async { RepositoryProvider.roomRepository.refreshRooms(propertyId) }
                val invoiceDeferred = async {
                    try { RepositoryProvider.invoiceRepository.refreshInvoices(propertyId, null) } catch (_: Exception) { Result.failure(Exception()) }
                }

                val reportRes = reportDeferred.await()
                val contractRes = contractDeferred.await()
                val roomRes = roomDeferred.await()
                val invoiceRes = invoiceDeferred.await()

                val contracts = contractRes.getOrNull() ?: cachedContracts
                val rooms = roomRes.getOrNull() ?: cachedRooms
                val latestInvoices = invoiceRes.getOrNull() ?: cachedInvoices
                val fallbackMonthly = buildMonthlySummariesFromInvoices(latestInvoices, now)
                val countByPeriod = latestInvoices
                    .filter { it.status != "DRAFT" && it.status != "CANCELLED" }
                    .groupingBy { normalizeMonthPeriod(it.period) }
                    .eachCount()

                val total = rooms.size
                val occupied = rooms.count { it.status == "OCCUPIED" }
                val rate = if (total > 0) (occupied * 100) / total else 0
                val monthlyTotal = contracts.sumOf { it.monthlyRent ?: 0.0 }
                val depositTotal = contracts.sumOf { it.deposit ?: 0.0 }

                if (reportRes != null && reportRes.isSuccessful && reportRes.body()?.code == 1000) {
                    val reportData = reportRes.body()?.result
                    val rawMonths = reportData?.months ?: emptyList()
                    val enrichedMonths = if (rawMonths.isNotEmpty()) {
                        rawMonths.map { item ->
                            val key = normalizeMonthPeriod(item.period)
                            item.copy(
                                invoiceCount = if (item.invoiceCount > 0) item.invoiceCount else (countByPeriod[key] ?: 0)
                            )
                        }
                    } else {
                        fallbackMonthly
                    }
                    val grandTot = reportData?.grandTotal?.takeIf { it > 0.0 }
                        ?: enrichedMonths.sumOf { it.totalRevenue }.takeIf { it > 0.0 }
                        ?: monthlyTotal
                    val grandP = reportData?.grandPaid?.takeIf { it > 0.0 }
                        ?: enrichedMonths.sumOf { it.totalPaid }

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        totalMonthlyRevenue = monthlyTotal,
                        totalDeposit = depositTotal,
                        totalRooms = total,
                        occupiedRooms = occupied,
                        occupancyRate = rate,
                        activeContracts = contracts,
                        monthlyData = enrichedMonths,
                        grandTotal = grandTot,
                        grandPaid = grandP,
                        grandUnpaid = (grandTot - grandP).coerceAtLeast(0.0)
                    )
                } else {
                    val realPaid = fallbackMonthly.sumOf { it.totalPaid }
                    val realTotal = fallbackMonthly.sumOf { it.totalRevenue }.takeIf { it > 0 } ?: monthlyTotal
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        totalMonthlyRevenue = monthlyTotal,
                        totalDeposit = depositTotal,
                        totalRooms = total,
                        occupiedRooms = occupied,
                        occupancyRate = rate,
                        activeContracts = contracts,
                        monthlyData = fallbackMonthly,
                        grandTotal = realTotal,
                        grandPaid = realPaid,
                        grandUnpaid = (realTotal - realPaid).coerceAtLeast(0.0)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = if (_uiState.value.totalRooms == 0 && _uiState.value.activeContracts.isEmpty()) {
                        e.toUserFriendlyMessage("Lỗi kết nối báo cáo")
                    } else null
                )
            }
        }
    }

    private fun buildMonthlySummariesFromInvoices(
        invoices: List<InvoiceSummaryResponse>,
        referenceDate: LocalDate
    ): List<MonthlyRevenueSummary> {
        val validInvoices = invoices.filter { it.status != "DRAFT" && it.status != "CANCELLED" }
        val grouped = validInvoices.groupBy { normalizeMonthPeriod(it.period) }
        return (5L downTo 0L).map { offset ->
            val monthDate = referenceDate.minusMonths(offset).withDayOfMonth(1)
            val key = monthDate.toString() // "yyyy-MM-01"
            val list = grouped[key].orEmpty()
            val total = list.sumOf { it.totalAmount }
            val paid = list.sumOf { it.paidAmount }
            MonthlyRevenueSummary(
                period = key,
                totalRevenue = total,
                totalPaid = paid,
                totalUnpaid = (total - paid).coerceAtLeast(0.0),
                invoiceCount = list.size
            )
        }
    }

    private fun normalizeMonthPeriod(period: String): String {
        return if (period.length >= 7) "${period.take(7)}-01" else period
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
