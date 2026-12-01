package com.uth.trohub.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.ContractResponse
import com.uth.trohub.data.model.PropertyRequest
import com.uth.trohub.data.model.PropertyResponse
import com.uth.trohub.data.model.RoomResponse
import com.uth.trohub.data.model.ServicePriceResponse
import com.uth.trohub.data.repository.RepositoryProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val properties: List<PropertyResponse> = emptyList(),
    val activeProperty: PropertyResponse? = null,
    val rooms: List<RoomResponse> = emptyList(),
    val activeContracts: List<ContractResponse> = emptyList(),
    val totalRooms: Int = 0,
    val occupiedRooms: Int = 0,
    val availableRooms: Int = 0,
    val occupancyRate: Int = 0,
    val totalMonthlyRent: Double = 0.0,
    val totalDeposit: Double = 0.0,
    val totalUtilityEstimate: Double = 0.0,
    val totalExpectedRevenue: Double = 0.0,
    val servicePrices: List<ServicePriceResponse> = emptyList()
)

class HomeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var lastLoadTime: Long = 0

    init {
        loadData()
    }

    fun loadData(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && _uiState.value.activeProperty != null && (now - lastLoadTime) < 10_000) {
            return
        }

        viewModelScope.launch {
            // 1. Tải tức thì từ Local Cache (Offline-First)
            val cachedProps = RepositoryProvider.propertyRepository.getCachedProperties()
            val savedPropertyId = TokenManager.getActivePropertyId()
            val cachedActive = cachedProps.find { it.id == savedPropertyId } ?: cachedProps.firstOrNull()

            if (cachedActive != null) {
                val cachedRooms = RepositoryProvider.roomRepository.getCachedRooms(cachedActive.id)
                val cachedContracts = RepositoryProvider.contractRepository.getCachedContracts(cachedActive.id)
                val cachedServices = RepositoryProvider.servicePriceRepository.getCachedServices(cachedActive.id)

                applyDataToState(
                    selectedProperty = cachedActive,
                    propertyList = cachedProps,
                    rooms = cachedRooms,
                    contracts = cachedContracts,
                    services = cachedServices,
                    setLoading = false
                )
            } else if (_uiState.value.activeProperty == null) {
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            }

            // 2. Fetch làm mới ngầm từ API
            try {
                val propResult = RepositoryProvider.propertyRepository.refreshProperties()
                val propertyList = propResult.getOrNull() ?: cachedProps
                val selectedProp = propertyList.find { it.id == savedPropertyId }
                    ?: propertyList.firstOrNull()

                if (selectedProp != null) {
                    TokenManager.saveActiveProperty(selectedProp.id, selectedProp.name)
                    refreshPropertyDetails(selectedProp, propertyList)
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        properties = propertyList,
                        activeProperty = null,
                        rooms = emptyList(),
                        activeContracts = emptyList(),
                        totalRooms = 0,
                        occupiedRooms = 0,
                        availableRooms = 0,
                        occupancyRate = 0
                    )
                }
            } catch (e: Exception) {
                // Nếu mất mạng nhưng đã có cache -> giữ nguyên cache và không chặn màn hình
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = if (_uiState.value.activeProperty == null) "Không có kết nối mạng: ${e.localizedMessage}" else null
                )
            }
        }
    }

    fun selectProperty(property: PropertyResponse) {
        TokenManager.saveActiveProperty(property.id, property.name)
        viewModelScope.launch {
            // Đọc cache phòng/dịch vụ của property mới ngay
            val cachedRooms = RepositoryProvider.roomRepository.getCachedRooms(property.id)
            val cachedContracts = RepositoryProvider.contractRepository.getCachedContracts(property.id)
            val cachedServices = RepositoryProvider.servicePriceRepository.getCachedServices(property.id)

            applyDataToState(
                selectedProperty = property,
                propertyList = _uiState.value.properties,
                rooms = cachedRooms,
                contracts = cachedContracts,
                services = cachedServices,
                setLoading = false
            )

            // Làm mới ngầm từ server
            refreshPropertyDetails(property, _uiState.value.properties)
        }
    }

    fun createProperty(name: String, address: String?, description: String?, onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                val res = RepositoryProvider.propertyRepository.createProperty(
                    PropertyRequest(name = name, address = address, description = description)
                )
                if (res.isSuccess) {
                    loadData(force = true)
                    onComplete()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Tạo nhà trọ thất bại: ${res.exceptionOrNull()?.message}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    private suspend fun refreshPropertyDetails(
        selectedProperty: PropertyResponse,
        propertyList: List<PropertyResponse>
    ) = coroutineScope {
        try {
            val roomDeferred = async { RepositoryProvider.roomRepository.refreshRooms(selectedProperty.id) }
            val contractDeferred = async { RepositoryProvider.contractRepository.refreshContracts(selectedProperty.id) }
            val serviceDeferred = async { RepositoryProvider.servicePriceRepository.refreshServices(selectedProperty.id) }

            val roomRes = roomDeferred.await()
            val contractRes = contractDeferred.await()
            val serviceRes = serviceDeferred.await()

            val rooms = roomRes.getOrNull() ?: RepositoryProvider.roomRepository.getCachedRooms(selectedProperty.id)
            val contracts = contractRes.getOrNull() ?: RepositoryProvider.contractRepository.getCachedContracts(selectedProperty.id)
            val services = serviceRes.getOrNull() ?: RepositoryProvider.servicePriceRepository.getCachedServices(selectedProperty.id)

            applyDataToState(
                selectedProperty = selectedProperty,
                propertyList = propertyList,
                rooms = rooms,
                contracts = contracts,
                services = services,
                setLoading = false
            )
            lastLoadTime = System.currentTimeMillis()
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                errorMessage = if (_uiState.value.rooms.isEmpty()) "Lỗi tải chi tiết: ${e.localizedMessage}" else null
            )
        }
    }

    private fun applyDataToState(
        selectedProperty: PropertyResponse,
        propertyList: List<PropertyResponse>,
        rooms: List<RoomResponse>,
        contracts: List<ContractResponse>,
        services: List<ServicePriceResponse>,
        setLoading: Boolean
    ) {
        val electricPrice = services.find { it.type == "ELECTRIC" }?.unitPrice ?: 3500.0
        val waterPrice = services.find { it.type == "WATER" }?.unitPrice ?: 20000.0

        val total = rooms.size
        val occupied = rooms.count { it.status == "OCCUPIED" }
        val available = rooms.count { it.status == "AVAILABLE" }
        val rate = if (total > 0) (occupied * 100) / total else 0
        val monthlyRentSum = contracts.sumOf { it.monthlyRent ?: 0.0 }
        val depositSum = contracts.sumOf { it.deposit ?: 0.0 }

        val utilityEstimateSum = contracts.mapIndexed { index, _ ->
            val electricUsage = (150.0 + index * 25) - (100.0 + index * 20)
            val waterUsage = (38.0 + index * 7) - (30.0 + index * 5)
            val otherServices = 100000.0
            (electricUsage * electricPrice) + (waterUsage * waterPrice) + otherServices
        }.sum()

        val totalExpected = monthlyRentSum + utilityEstimateSum

        _uiState.value = _uiState.value.copy(
            isLoading = setLoading,
            properties = propertyList,
            activeProperty = selectedProperty,
            rooms = rooms,
            activeContracts = contracts,
            totalRooms = total,
            occupiedRooms = occupied,
            availableRooms = available,
            occupancyRate = rate,
            totalMonthlyRent = monthlyRentSum,
            totalDeposit = depositSum,
            totalUtilityEstimate = utilityEstimateSum,
            totalExpectedRevenue = totalExpected,
            servicePrices = services
        )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
