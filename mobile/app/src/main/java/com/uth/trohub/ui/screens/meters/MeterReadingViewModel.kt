package com.uth.trohub.ui.screens.meters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.InvoiceGenerationRequest
import com.uth.trohub.data.model.MeterReadingRequest
import com.uth.trohub.data.network.RetrofitClient
import com.uth.trohub.data.repository.RepositoryProvider
import com.uth.trohub.data.repository.getErrorMessage
import com.uth.trohub.data.repository.toUserFriendlyMessage
import com.google.gson.JsonParser
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Model thông tin phòng phục vụ ghi chỉ số điện nước
 */
data class MeterRoomItem(
    val roomId: String,
    val roomCode: String,
    val tenantName: String?,
    val monthlyRent: Double,
    val previousElectric: Double = 0.0,
    val previousWater: Double = 0.0
)

/**
 * State chứa dữ liệu ghi chỉ số điện nước & tính toán real-time
 */
data class MeterReadingUiState(
    val isLoading: Boolean = false,
    val isLoadingRoomReading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val infoMessage: String? = null,
    val alreadyRecordedInPeriod: Boolean = false,
    val alreadyInvoicedInPeriod: Boolean = false,

    // Danh sách phòng
    val rooms: List<MeterRoomItem> = emptyList(),
    val selectedRoomIndex: Int = 0,

    // Đơn giá & ServicePriceId
    val electricServicePriceId: String? = null,
    val waterServicePriceId: String? = null,
    val electricUnitPrice: Double = 3500.0,
    val waterUnitPrice: Double = 20000.0,

    // Kỳ ghi chỉ số
    val selectedPeriod: String = LocalDate.now().withDayOfMonth(1).toString(),

    // Dữ liệu nhập Điện
    val previousElectric: Double = 0.0,
    val currentElectricInput: String = "0",

    // Dữ liệu nhập Nước
    val previousWater: Double = 0.0,
    val currentWaterInput: String = "0"
) {
    val currentRoom: MeterRoomItem?
        get() = rooms.getOrNull(selectedRoomIndex)

    // --- Tính toán Real-time Điện ---
    val currentElectricNum: Double
        get() = currentElectricInput.toDoubleOrNull() ?: previousElectric

    val electricConsumption: Double
        get() = (currentElectricNum - previousElectric).coerceAtLeast(0.0)

    val electricTemporaryCost: Double
        get() = electricConsumption * electricUnitPrice

    // --- Tính toán Real-time Nước ---
    val currentWaterNum: Double
        get() = currentWaterInput.toDoubleOrNull() ?: previousWater

    val waterConsumption: Double
        get() = (currentWaterNum - previousWater).coerceAtLeast(0.0)

    val waterTemporaryCost: Double
        get() = waterConsumption * waterUnitPrice

    // Tổng tiền dịch vụ điện nước tạm tính
    val totalServiceCost: Double
        get() = electricTemporaryCost + waterTemporaryCost
}

class MeterReadingViewModel : ViewModel() {

    private data class RoomMeterCache(
        val prevElec: Double,
        val curElecInput: String,
        val prevWater: Double,
        val curWaterInput: String,
        val alreadyRecorded: Boolean,
        val alreadyInvoiced: Boolean,
        val infoMessage: String?
    )

    private val _uiState = MutableStateFlow(MeterReadingUiState())
    val uiState: StateFlow<MeterReadingUiState> = _uiState.asStateFlow()
    private val roomMeterCache = mutableMapOf<String, RoomMeterCache>()

    init {
        loadData()
    }

    /**
     * Tải danh sách phòng, biểu giá dịch vụ và chỉ số cũ từ Cache và Backend
     */
    fun loadData() {
        val propertyId = TokenManager.getActivePropertyId()
        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isLoadingRoomReading = false,
                errorMessage = "Vui lòng chọn hoặc tạo nhà trọ trước khi ghi chỉ số."
            )
            return
        }

        viewModelScope.launch {
            // 1. Tải tức thì từ Local Cache (Offline-First, < 20ms)
            val cachedRooms = RepositoryProvider.roomRepository.getCachedRooms(propertyId)
            val cachedContracts = RepositoryProvider.contractRepository.getCachedContracts(propertyId)
            val cachedServices = RepositoryProvider.servicePriceRepository.getCachedServices(propertyId)

            val contractByRoomId = cachedContracts.associateBy { it.roomId }
            val elecService = cachedServices.find { it.type == "ELECTRIC" || it.name.contains("Điện", ignoreCase = true) }
            val waterService = cachedServices.find { it.type == "WATER" || it.name.contains("Nước", ignoreCase = true) }

            val elecPrice = elecService?.unitPrice ?: 3500.0
            val waterPrice = waterService?.unitPrice ?: 20000.0

            if (cachedRooms.isNotEmpty()) {
                val roomItems = cachedRooms.map { room ->
                    val contract = contractByRoomId[room.id]
                    MeterRoomItem(
                        roomId = room.id,
                        roomCode = room.code,
                        tenantName = contract?.tenantName ?: if (room.status == "AVAILABLE") "Trống" else "Chưa có khách",
                        monthlyRent = room.price,
                        previousElectric = 0.0,
                        previousWater = 0.0
                    )
                }

                val first = roomItems.first()
                val cachedReading = roomMeterCache[first.roomId]
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingRoomReading = cachedReading == null,
                    rooms = roomItems,
                    selectedRoomIndex = 0,
                    electricServicePriceId = elecService?.id,
                    waterServicePriceId = waterService?.id,
                    electricUnitPrice = elecPrice,
                    waterUnitPrice = waterPrice,
                    previousElectric = cachedReading?.prevElec ?: 0.0,
                    currentElectricInput = cachedReading?.curElecInput ?: "0",
                    previousWater = cachedReading?.prevWater ?: 0.0,
                    currentWaterInput = cachedReading?.curWaterInput ?: "0",
                    alreadyRecordedInPeriod = cachedReading?.alreadyRecorded ?: false,
                    alreadyInvoicedInPeriod = cachedReading?.alreadyInvoiced ?: false,
                    infoMessage = cachedReading?.infoMessage
                )

                // Lấy ngay chỉ số cũ thực tế cho phòng đầu tiên
                fetchLatestReadingForRoom(first.roomId)
            } else {
                _uiState.value = _uiState.value.copy(isLoading = true, isLoadingRoomReading = true, errorMessage = null)
            }

            // 2. Làm mới song song từ Network nếu cần
            try {
                val roomDeferred = async { RetrofitClient.roomApi.list(propertyId) }
                val serviceDeferred = async { RetrofitClient.servicePriceApi.list(propertyId) }
                val contractDeferred = async { RetrofitClient.contractApi.list(propertyId, "ACTIVE") }

                val roomRes = roomDeferred.await()
                val serviceRes = serviceDeferred.await()
                val contractRes = contractDeferred.await()

                val rawRooms = if (roomRes.isSuccessful && roomRes.body()?.code == 1000) {
                    roomRes.body()?.result ?: emptyList()
                } else emptyList()

                val services = if (serviceRes.isSuccessful && serviceRes.body()?.code == 1000) {
                    serviceRes.body()?.result ?: emptyList()
                } else emptyList()

                val contracts = if (contractRes.isSuccessful && contractRes.body()?.code == 1000) {
                    contractRes.body()?.result?.items ?: emptyList()
                } else emptyList()

                val updatedContractByRoomId = contracts.associateBy { it.roomId }
                val updatedElecService = services.find { it.type == "ELECTRIC" || it.name.contains("Điện", ignoreCase = true) }
                val updatedWaterService = services.find { it.type == "WATER" || it.name.contains("Nước", ignoreCase = true) }

                if (rawRooms.isNotEmpty()) {
                    val currentSelectedId = _uiState.value.currentRoom?.roomId

                    val roomItems = rawRooms.map { room ->
                        val contract = updatedContractByRoomId[room.id]
                        val existingRoom = _uiState.value.rooms.find { it.roomId == room.id }
                        MeterRoomItem(
                            roomId = room.id,
                            roomCode = room.code,
                            tenantName = contract?.tenantName ?: if (room.status == "AVAILABLE") "Trống" else "Chưa có khách",
                            monthlyRent = room.price,
                            previousElectric = existingRoom?.previousElectric ?: 0.0,
                            previousWater = existingRoom?.previousWater ?: 0.0
                        )
                    }

                    val newIndex = if (currentSelectedId != null) {
                        val idx = roomItems.indexOfFirst { it.roomId == currentSelectedId }
                        if (idx >= 0) idx else 0
                    } else 0

                    val activeRoom = roomItems.getOrNull(newIndex) ?: roomItems.first()

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        rooms = roomItems,
                        selectedRoomIndex = newIndex,
                        electricServicePriceId = updatedElecService?.id ?: _uiState.value.electricServicePriceId,
                        waterServicePriceId = updatedWaterService?.id ?: _uiState.value.waterServicePriceId,
                        electricUnitPrice = updatedElecService?.unitPrice ?: elecPrice,
                        waterUnitPrice = updatedWaterService?.unitPrice ?: waterPrice
                    )

                    // Cập nhật chỉ số mới nhất cho phòng đang chọn
                    fetchLatestReadingForRoom(activeRoom.roomId)
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, isLoadingRoomReading = false)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingRoomReading = false,
                    errorMessage = if (_uiState.value.rooms.isEmpty()) e.toUserFriendlyMessage("Lỗi tải danh sách phòng") else null
                )
            }
        }
    }

    fun selectRoom(index: Int) {
        val room = _uiState.value.rooms.getOrNull(index) ?: return
        val cached = roomMeterCache[room.roomId]
        _uiState.value = _uiState.value.copy(
            selectedRoomIndex = index,
            isLoadingRoomReading = cached == null,
            previousElectric = cached?.prevElec ?: room.previousElectric,
            currentElectricInput = cached?.curElecInput ?: (room.previousElectric + 35).toInt().toString(),
            previousWater = cached?.prevWater ?: room.previousWater,
            currentWaterInput = cached?.curWaterInput ?: (room.previousWater + 5).toInt().toString(),
            errorMessage = null,
            infoMessage = cached?.infoMessage,
            alreadyRecordedInPeriod = cached?.alreadyRecorded ?: false,
            alreadyInvoicedInPeriod = cached?.alreadyInvoiced ?: false
        )
        fetchLatestReadingForRoom(room.roomId)
    }

    private fun fetchLatestReadingForRoom(roomId: String) {
        val propertyId = TokenManager.getActivePropertyId() ?: return
        val currentPeriod = _uiState.value.selectedPeriod
        viewModelScope.launch {
            if (!roomMeterCache.containsKey(roomId) && _uiState.value.currentRoom?.roomId == roomId) {
                _uiState.value = _uiState.value.copy(isLoadingRoomReading = true)
            }
            try {
                val cachedInvoices = try {
                    RepositoryProvider.invoiceRepository.getCachedInvoices(propertyId)
                } catch (_: Exception) {
                    emptyList()
                }
                val latestDeferred = async { RetrofitClient.meterReadingApi.latest(propertyId, roomId) }
                val invoiceDeferred = async {
                    try {
                        RetrofitClient.invoiceApi.list(propertyId, period = currentPeriod)
                    } catch (_: Exception) {
                        null
                    }
                }

                val latestRes = latestDeferred.await()
                val invoiceRes = invoiceDeferred.await()
                val hasInvoice = if (invoiceRes?.isSuccessful == true && invoiceRes.body()?.code == 1000) {
                    invoiceRes.body()?.result?.any { it.roomId == roomId } == true
                } else {
                    cachedInvoices.any { it.roomId == roomId && it.period.startsWith(currentPeriod.take(7)) }
                }

                if (latestRes.isSuccessful && latestRes.body()?.code == 1000) {
                    val latestList = latestRes.body()?.result ?: emptyList()
                    val state = _uiState.value
                    val elecServiceId = state.electricServicePriceId
                    val waterServiceId = state.waterServicePriceId

                    val foundElec = latestList.find { it.servicePriceId == elecServiceId || it.serviceName?.contains("Điện", true) == true }
                    val foundWater = latestList.find { it.servicePriceId == waterServiceId || it.serviceName?.contains("Nước", true) == true }

                    val elecRecordedThisPeriod = foundElec?.period == currentPeriod
                    val waterRecordedThisPeriod = foundWater?.period == currentPeriod
                    val bothRecordedThisPeriod = elecRecordedThisPeriod && waterRecordedThisPeriod

                    val prevElec = if (elecRecordedThisPeriod) foundElec!!.previousValue else (foundElec?.currentValue ?: 0.0)
                    val curElecStr = if (elecRecordedThisPeriod) foundElec!!.currentValue.toInt().toString() else (prevElec + 35).toInt().toString()

                    val prevWater = if (waterRecordedThisPeriod) foundWater!!.previousValue else (foundWater?.currentValue ?: 0.0)
                    val curWaterStr = if (waterRecordedThisPeriod) foundWater!!.currentValue.toInt().toString() else (prevWater + 5).toInt().toString()

                    // Cập nhật trong danh sách phòng
                    val updatedRooms = _uiState.value.rooms.map { r ->
                        if (r.roomId == roomId) {
                            r.copy(previousElectric = prevElec, previousWater = prevWater)
                        } else r
                    }

                    val targetRoom = updatedRooms.find { it.roomId == roomId }
                    val roomCode = targetRoom?.roomCode ?: ""
                    val infoMsg = when {
                        bothRecordedThisPeriod && hasInvoice ->
                            "Phòng $roomCode đã ghi chỉ số (${prevElec.toInt()}→$curElecStr kWh, ${prevWater.toInt()}→$curWaterStr m³) và đã lập hóa đơn kỳ này."
                        bothRecordedThisPeriod ->
                            "Phòng $roomCode đã ghi chỉ số kỳ này (${prevElec.toInt()}→$curElecStr kWh, ${prevWater.toInt()}→$curWaterStr m³). Bấm nút bên dưới để lập hóa đơn."
                        hasInvoice ->
                            "Phòng $roomCode đã có hóa đơn kỳ này."
                        else -> null
                    }

                    roomMeterCache[roomId] = RoomMeterCache(
                        prevElec = prevElec,
                        curElecInput = curElecStr,
                        prevWater = prevWater,
                        curWaterInput = curWaterStr,
                        alreadyRecorded = bothRecordedThisPeriod,
                        alreadyInvoiced = hasInvoice,
                        infoMessage = infoMsg
                    )

                    // Nếu phòng đang chọn là phòng này, cập nhật luôn hiển thị chỉ số
                    val cur = _uiState.value.currentRoom
                    if (cur?.roomId == roomId) {
                        _uiState.value = _uiState.value.copy(
                            isLoadingRoomReading = false,
                            rooms = updatedRooms,
                            previousElectric = prevElec,
                            currentElectricInput = curElecStr,
                            previousWater = prevWater,
                            currentWaterInput = curWaterStr,
                            alreadyRecordedInPeriod = bothRecordedThisPeriod,
                            alreadyInvoicedInPeriod = hasInvoice,
                            infoMessage = infoMsg
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(rooms = updatedRooms)
                    }
                } else if (_uiState.value.currentRoom?.roomId == roomId) {
                    _uiState.value = _uiState.value.copy(isLoadingRoomReading = false)
                }
            } catch (_: Exception) {
                if (_uiState.value.currentRoom?.roomId == roomId) {
                    _uiState.value = _uiState.value.copy(isLoadingRoomReading = false)
                }
            }
        }
    }

    fun onElectricInputChange(input: String) {
        val filtered = input.filter { it.isDigit() }
        _uiState.value = _uiState.value.copy(currentElectricInput = filtered, errorMessage = null)
    }

    fun onWaterInputChange(input: String) {
        val filtered = input.filter { it.isDigit() }
        _uiState.value = _uiState.value.copy(currentWaterInput = filtered, errorMessage = null)
    }

    private fun parseReadingCreateError(res: retrofit2.Response<*>): Pair<Boolean, String?> {
        if (res.isSuccessful) return Pair(false, null)
        val rawBody = try { res.errorBody()?.string() } catch (_: Exception) { null }
        val parsed = try {
            if (!rawBody.isNullOrBlank()) JsonParser.parseString(rawBody).asJsonObject else null
        } catch (_: Exception) { null }
        val code = parsed?.get("code")?.asInt
        val msg = parsed?.get("message")?.asString
        val alreadyExists = res.code() == 409 || code == 1707 ||
            (msg?.contains("đã có chỉ số", ignoreCase = true) == true)
        return Pair(alreadyExists, msg ?: "Mã lỗi ${res.code()}")
    }

    /**
     * Gửi chỉ số điện nước lên Backend (POST /properties/{id}/meter-readings)
     * và tự động lập hóa đơn cho phòng đó (POST /properties/{id}/invoices/generate).
     */
    fun saveMeterAndGenerateInvoice(onSuccess: (roomCode: String, total: Double, message: String) -> Unit) {
        val state = _uiState.value
        val room = state.currentRoom ?: return
        val propertyId = TokenManager.getActivePropertyId()

        if (state.alreadyInvoicedInPeriod) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Phòng ${room.roomCode} đã lập hóa đơn kỳ này rồi."
            )
            return
        }

        if (state.currentElectricNum < state.previousElectric || state.currentWaterNum < state.previousWater) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Chỉ số mới không được nhỏ hơn chỉ số cũ."
            )
            return
        }

        if (propertyId.isNullOrBlank() || state.electricServicePriceId.isNullOrBlank() || state.waterServicePriceId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Không tìm thấy thông tin khu trọ hoặc biểu giá Điện/Nước. Vui lòng thiết lập trong Cài đặt."
            )
            return
        }

        _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)

        viewModelScope.launch {
            try {
                var elecExists = state.alreadyRecordedInPeriod
                var waterExists = state.alreadyRecordedInPeriod

                if (!state.alreadyRecordedInPeriod) {
                    val elecReq = MeterReadingRequest(
                        roomId = room.roomId,
                        servicePriceId = state.electricServicePriceId,
                        period = state.selectedPeriod,
                        previousValue = state.previousElectric,
                        currentValue = state.currentElectricNum
                    )
                    val waterReq = MeterReadingRequest(
                        roomId = room.roomId,
                        servicePriceId = state.waterServicePriceId,
                        period = state.selectedPeriod,
                        previousValue = state.previousWater,
                        currentValue = state.currentWaterNum
                    )

                    val elecDeferred = async { RetrofitClient.meterReadingApi.create(propertyId, elecReq) }
                    val waterDeferred = async { RetrofitClient.meterReadingApi.create(propertyId, waterReq) }

                    val elecRes = elecDeferred.await()
                    val waterRes = waterDeferred.await()

                    val (eExists, elecErr) = parseReadingCreateError(elecRes)
                    val (wExists, waterErr) = parseReadingCreateError(waterRes)
                    elecExists = eExists
                    waterExists = wExists

                    if (!elecRes.isSuccessful && !elecExists) {
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            errorMessage = "Lỗi lưu chỉ số điện: ${elecErr ?: elecRes.code()}"
                        )
                        return@launch
                    }

                    if (!waterRes.isSuccessful && !waterExists) {
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            errorMessage = "Lỗi lưu chỉ số nước: ${waterErr ?: waterRes.code()}"
                        )
                        return@launch
                    }
                }

                // Tự động tạo hóa đơn thật cho phòng vừa ghi chỉ số
                val dueDate = try {
                    LocalDate.parse(state.selectedPeriod).plusDays(14).toString()
                } catch (_: Exception) {
                    null
                }
                val genReq = InvoiceGenerationRequest(
                    period = state.selectedPeriod,
                    roomIds = listOf(room.roomId),
                    dueDate = dueDate
                )
                val genRes = RetrofitClient.invoiceApi.generate(propertyId, genReq)

                if (genRes.isSuccessful && genRes.body()?.code == 1000) {
                    val result = genRes.body()?.result
                    val created = result?.created ?: emptyList()
                    val skipped = result?.skipped ?: emptyList()

                    if (created.isNotEmpty()) {
                        // Làm mới SQLite cache hóa đơn khi có hóa đơn mới tạo
                        try {
                            RepositoryProvider.invoiceRepository.refreshInvoices(propertyId, state.selectedPeriod)
                        } catch (_: Exception) {}

                        val createdInv = created.first()
                        val msg = "Đã lưu chỉ số & tạo hóa đơn phòng ${room.roomCode} thành công!"
                        roomMeterCache[room.roomId] = RoomMeterCache(
                            prevElec = state.previousElectric,
                            curElecInput = state.currentElectricInput,
                            prevWater = state.previousWater,
                            curWaterInput = state.currentWaterInput,
                            alreadyRecorded = true,
                            alreadyInvoiced = true,
                            infoMessage = "Phòng ${room.roomCode} đã ghi chỉ số và đã lập hóa đơn kỳ này."
                        )
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            successMessage = msg,
                            alreadyRecordedInPeriod = true,
                            alreadyInvoicedInPeriod = true
                        )
                        onSuccess(room.roomCode, createdInv.totalAmount, msg)
                    } else {
                        val skip = skipped.firstOrNull()
                        when (skip?.reason) {
                            "ALREADY_INVOICED" -> {
                                if (elecExists && waterExists) {
                                    _uiState.value = _uiState.value.copy(
                                        isSubmitting = false,
                                        alreadyRecordedInPeriod = true,
                                        alreadyInvoicedInPeriod = true,
                                        errorMessage = "Phòng ${room.roomCode} đã ghi chỉ số và đã lập hóa đơn kỳ này rồi."
                                    )
                                } else {
                                    val msg = "Đã lưu chỉ số phòng ${room.roomCode} (phòng đã có hóa đơn kỳ này)."
                                    _uiState.value = _uiState.value.copy(
                                        isSubmitting = false,
                                        alreadyInvoicedInPeriod = true,
                                        successMessage = msg
                                    )
                                    onSuccess(room.roomCode, 0.0, msg)
                                }
                            }
                            "NO_ACTIVE_CONTRACT" -> {
                                val msg = "Đã lưu chỉ số phòng ${room.roomCode} (chưa tạo hóa đơn do phòng chưa có hợp đồng thuê)."
                                _uiState.value = _uiState.value.copy(
                                    isSubmitting = false,
                                    alreadyRecordedInPeriod = true,
                                    successMessage = msg
                                )
                                onSuccess(room.roomCode, 0.0, msg)
                            }
                            else -> {
                                _uiState.value = _uiState.value.copy(
                                    isSubmitting = false,
                                    errorMessage = skip?.detail ?: "Đã lưu chỉ số nhưng chưa tạo được hóa đơn."
                                )
                            }
                        }
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = genRes.getErrorMessage("Đã lưu chỉ số nhưng tạo hóa đơn thất bại (${genRes.code()})")
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = e.toUserFriendlyMessage("Lỗi kết nối khi lưu chỉ số & tạo hóa đơn")
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
