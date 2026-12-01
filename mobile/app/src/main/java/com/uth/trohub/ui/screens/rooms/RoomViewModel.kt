package com.uth.trohub.ui.screens.rooms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.*
import com.uth.trohub.data.network.RetrofitClient
import com.uth.trohub.data.repository.RepositoryProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RoomItemUiModel(
    val id: String,
    val code: String,
    val block: String?,
    val floor: Int?,
    val areaM2: Double?,
    val price: Double,
    val status: String, // AVAILABLE, OCCUPIED, MAINTENANCE
    val description: String?,
    val tenantName: String? = null,
    val tenantPhone: String? = null,
    val contractId: String? = null,
    val occupants: Int? = null
)

data class RoomListUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val propertyName: String = "",
    val rooms: List<RoomItemUiModel> = emptyList(),
    val tenants: List<TenantResponse> = emptyList(),
    val selectedFilter: String = "ALL", // ALL, OCCUPIED, AVAILABLE, MAINTENANCE
    val searchQuery: String = "",
    val togglingRoomId: String? = null
)

class RoomViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RoomListUiState())
    val uiState: StateFlow<RoomListUiState> = _uiState.asStateFlow()
    private var lastLoadTime: Long = 0

    init {
        loadRooms()
        loadTenants()
    }

    fun loadRooms(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && _uiState.value.rooms.isNotEmpty() && (now - lastLoadTime) < 10_000) {
            return
        }

        val propertyId = TokenManager.getActivePropertyId()
        val propertyName = TokenManager.getActivePropertyName() ?: "Khu nhà trọ"

        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Vui lòng chọn hoặc tạo nhà trọ ở trang chủ trước"
            )
            return
        }

        viewModelScope.launch {
            // 1. Tải tức thì từ Local Cache (Offline-First)
            val cachedRooms = RepositoryProvider.roomRepository.getCachedRooms(propertyId)
            val cachedContracts = RepositoryProvider.contractRepository.getCachedContracts(propertyId)

            if (cachedRooms.isNotEmpty()) {
                val contractByRoomId = cachedContracts.associateBy { it.roomId }
                val uiRooms = cachedRooms.map { room ->
                    val contract = contractByRoomId[room.id]
                    RoomItemUiModel(
                        id = room.id,
                        code = room.code,
                        block = room.block,
                        floor = room.floor,
                        areaM2 = room.areaM2,
                        price = room.price,
                        status = room.status,
                        description = room.description,
                        tenantName = contract?.tenantName,
                        contractId = contract?.id,
                        occupants = contract?.occupants ?: 1
                    )
                }
                _uiState.value = _uiState.value.copy(
                    rooms = uiRooms,
                    propertyName = propertyName,
                    isLoading = false
                )
            } else if (_uiState.value.rooms.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    isLoading = true,
                    errorMessage = null,
                    propertyName = propertyName
                )
            }

            // 2. Fetch làm mới ngầm từ API
            try {
                val roomDeferred = async { RepositoryProvider.roomRepository.refreshRooms(propertyId) }
                val contractDeferred = async { RepositoryProvider.contractRepository.refreshContracts(propertyId) }

                val roomRes = roomDeferred.await()
                val contractRes = contractDeferred.await()

                val rawRooms = roomRes.getOrNull() ?: cachedRooms
                val contracts = contractRes.getOrNull() ?: cachedContracts

                val contractByRoomId = contracts.associateBy { it.roomId }
                val uiRooms = rawRooms.map { room ->
                    val contract = contractByRoomId[room.id]
                    RoomItemUiModel(
                        id = room.id,
                        code = room.code,
                        block = room.block,
                        floor = room.floor,
                        areaM2 = room.areaM2,
                        price = room.price,
                        status = room.status,
                        description = room.description,
                        tenantName = contract?.tenantName,
                        contractId = contract?.id,
                        occupants = contract?.occupants ?: 1
                    )
                }

                lastLoadTime = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    rooms = uiRooms,
                    propertyName = propertyName
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = if (_uiState.value.rooms.isEmpty()) "Lỗi kết nối: ${e.localizedMessage}" else null
                )
            }
        }
    }

    fun loadTenants() {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            val cachedTenants = RepositoryProvider.tenantRepository.getCachedTenants(propertyId)
            if (cachedTenants.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(tenants = cachedTenants)
            }

            try {
                val res = RepositoryProvider.tenantRepository.refreshTenants(propertyId)
                if (res.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        tenants = res.getOrDefault(cachedTenants)
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun setFilter(filter: String) {
        _uiState.value = _uiState.value.copy(selectedFilter = filter)
    }

    fun setSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun createRoom(
        code: String,
        price: Double,
        block: String?,
        floor: Int?,
        areaM2: Double?,
        desc: String?,
        onSuccess: () -> Unit,
        onError: ((String) -> Unit)? = null
    ) {
        val propertyId = TokenManager.getActivePropertyId() ?: run {
            val err = "Vui lòng chọn hoặc tạo nhà trọ ở trang chủ trước"
            _uiState.value = _uiState.value.copy(errorMessage = err)
            onError?.invoke(err)
            return
        }
        viewModelScope.launch {
            try {
                val req = RoomRequest(
                    code = code,
                    price = price,
                    block = block,
                    floor = floor,
                    areaM2 = areaM2,
                    description = desc
                )
                val res = RepositoryProvider.roomRepository.createRoom(propertyId, req)
                if (res.isSuccess) {
                    _uiState.value = _uiState.value.copy(errorMessage = null)
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    val errMsg = res.exceptionOrNull()?.message ?: "Thêm phòng thất bại"
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Thêm phòng thất bại: $errMsg"
                    )
                    onError?.invoke(errMsg)
                }
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Lỗi hệ thống"
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: $errMsg")
                onError?.invoke(errMsg)
            }
        }
    }

    fun toggleRoomStatus(roomId: String, currentStatus: String) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        val newStatus = if (currentStatus == "AVAILABLE") "MAINTENANCE" else "AVAILABLE"
        val previousRooms = _uiState.value.rooms

        // Cập nhật lạc quan ngay lập tức trên UI
        val updatedRooms = previousRooms.map { room ->
            if (room.id == roomId) room.copy(status = newStatus) else room
        }
        _uiState.value = _uiState.value.copy(
            rooms = updatedRooms,
            togglingRoomId = roomId
        )

        viewModelScope.launch {
            val res = RepositoryProvider.roomRepository.changeStatus(propertyId, roomId, newStatus)
            if (res.isSuccess) {
                _uiState.value = _uiState.value.copy(togglingRoomId = null)
                loadRooms(force = true)
            } else {
                // Hoàn tác nếu lỗi
                _uiState.value = _uiState.value.copy(
                    rooms = previousRooms,
                    togglingRoomId = null,
                    errorMessage = "Không thể đổi trạng thái phòng: ${res.exceptionOrNull()?.message}"
                )
            }
        }
    }

    fun createContract(
        roomId: String,
        tenantId: String,
        startDate: String,
        deposit: Double?,
        monthlyRent: Double?,
        occupants: Int = 1,
        note: String?,
        onSuccess: () -> Unit
    ) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val req = ContractCreationRequest(
                    roomId = roomId,
                    tenantId = tenantId,
                    startDate = startDate,
                    deposit = deposit,
                    monthlyRent = monthlyRent,
                    occupants = occupants,
                    note = note
                )
                val res = RepositoryProvider.contractRepository.createContract(propertyId, req)
                if (res.isSuccess) {
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Tạo hợp đồng thất bại: ${res.exceptionOrNull()?.message}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun createTenantAndContract(
        roomId: String,
        fullName: String,
        phone: String?,
        idNumber: String?,
        note: String? = null,
        startDate: String,
        deposit: Double?,
        monthlyRent: Double?,
        occupants: Int = 1,
        onSuccess: () -> Unit
    ) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val tenantRes = RepositoryProvider.tenantRepository.createTenant(
                    propertyId,
                    TenantRequest(fullName = fullName, phone = phone, idNumber = idNumber, note = note)
                )
                if (tenantRes.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Tạo khách thuê thất bại: ${tenantRes.exceptionOrNull()?.message}"
                    )
                    return@launch
                }

                val newTenantId = tenantRes.getOrNull()?.id ?: return@launch
                val contractReq = ContractCreationRequest(
                    roomId = roomId,
                    tenantId = newTenantId,
                    startDate = startDate,
                    deposit = deposit,
                    monthlyRent = monthlyRent,
                    occupants = occupants
                )
                val contractRes = RepositoryProvider.contractRepository.createContract(propertyId, contractReq)
                if (contractRes.isSuccess) {
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Tạo hợp đồng thất bại: ${contractRes.exceptionOrNull()?.message}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun terminateContract(contractId: String, onSuccess: () -> Unit) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val res = RetrofitClient.contractApi.terminate(propertyId, contractId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Thanh lý hợp đồng thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun renewContract(contractId: String, endDate: String, monthlyRent: Double?, onSuccess: () -> Unit) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val req = ContractRenewRequest(endDate = endDate, monthlyRent = monthlyRent)
                val res = RetrofitClient.contractApi.renew(propertyId, contractId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Gia hạn hợp đồng thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun updateOccupants(contractId: String, occupants: Int, onSuccess: () -> Unit) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val req = ContractOccupantsRequest(occupants = occupants)
                val res = RetrofitClient.contractApi.updateOccupants(propertyId, contractId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Cập nhật số người thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun updateRoom(
        roomId: String,
        code: String,
        block: String?,
        floor: Int?,
        areaM2: Double?,
        price: Double,
        description: String?,
        onSuccess: () -> Unit = {},
        onError: ((String) -> Unit)? = null
    ) {
        val propertyId = TokenManager.getActivePropertyId() ?: run {
            val err = "Vui lòng chọn hoặc tạo nhà trọ ở trang chủ trước"
            _uiState.value = _uiState.value.copy(errorMessage = err)
            onError?.invoke(err)
            return
        }
        viewModelScope.launch {
            try {
                val req = RoomRequest(
                    code = code.trim(),
                    block = block?.trim()?.ifEmpty { null },
                    floor = floor,
                    areaM2 = areaM2,
                    price = price,
                    description = description?.trim()?.ifEmpty { null }
                )
                val res = RepositoryProvider.roomRepository.updateRoom(propertyId, roomId, req)
                if (res.isSuccess) {
                    _uiState.value = _uiState.value.copy(errorMessage = null)
                    loadRooms(force = true)
                    onSuccess()
                } else {
                    val errMsg = res.exceptionOrNull()?.message ?: "Cập nhật phòng thất bại"
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Cập nhật phòng thất bại: $errMsg"
                    )
                    onError?.invoke(errMsg)
                }
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Lỗi hệ thống"
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: $errMsg")
                onError?.invoke(errMsg)
            }
        }
    }

    fun deleteRoom(roomId: String) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        viewModelScope.launch {
            try {
                val res = RepositoryProvider.roomRepository.deleteRoom(propertyId, roomId)
                if (res.isSuccess) {
                    loadRooms(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Không thể xóa phòng: Phòng đang có hợp đồng hoặc lỗi server"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
