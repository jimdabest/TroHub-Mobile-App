package com.uth.trohub.ui.screens.settings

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

data class SettingsUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val userProfile: UserResponse? = null,
    val activeProperty: PropertyResponse? = null,
    val members: List<MemberResponse> = emptyList(),
    val servicePrices: List<ServicePriceResponse> = emptyList(),
    val bankName: String = "",
    val bankAccount: String = "",
    val bankAccountHolder: String = "",
    val isLoggedOut: Boolean = false
) {
    val isOwner: Boolean
        get() = activeProperty?.myRole == "OWNER"
}

class SettingsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    private var lastLoadTime: Long = 0

    init {
        loadData()
    }

    fun loadData(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && _uiState.value.userProfile != null && (now - lastLoadTime) < 15_000) {
            return
        }

        viewModelScope.launch {
            val savedPropertyId = TokenManager.getActivePropertyId()
            val cachedProps = try { RepositoryProvider.propertyRepository.getCachedProperties() } catch (_: Exception) { emptyList() }
            val cachedActiveProp = cachedProps.find { it.id == savedPropertyId } ?: cachedProps.firstOrNull()
            val cachedServices = if (cachedActiveProp != null) {
                try { RepositoryProvider.servicePriceRepository.getCachedServices(cachedActiveProp.id) } catch (_: Exception) { emptyList() }
            } else emptyList()

            if (cachedActiveProp != null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    activeProperty = cachedActiveProp,
                    servicePrices = cachedServices,
                    bankName = cachedActiveProp.bankName ?: TokenManager.getBankName() ?: "",
                    bankAccount = cachedActiveProp.bankAccountNumber ?: TokenManager.getBankAccount() ?: "",
                    bankAccountHolder = cachedActiveProp.bankAccountHolder ?: ""
                )
            } else if (_uiState.value.userProfile == null) {
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            }

            try {
                var propertyId = TokenManager.getActivePropertyId()
                if (propertyId.isNullOrBlank()) {
                    val listRes = RetrofitClient.propertyApi.listMine()
                    if (listRes.isSuccessful && listRes.body()?.code == 1000) {
                        val first = listRes.body()?.result?.firstOrNull()
                        if (first != null) {
                            propertyId = first.id
                            TokenManager.saveActiveProperty(first.id, first.name)
                        }
                    }
                }

                val userDeferred = async { RetrofitClient.userApi.getMyInfo() }
                val propertyDeferred = async {
                    if (!propertyId.isNullOrBlank()) {
                        RetrofitClient.propertyApi.get(propertyId)
                    } else null
                }
                val membersDeferred = async {
                    if (!propertyId.isNullOrBlank()) {
                        RetrofitClient.propertyApi.listMembers(propertyId)
                    } else null
                }
                val serviceDeferred = async {
                    if (!propertyId.isNullOrBlank()) {
                        RepositoryProvider.servicePriceRepository.refreshServices(propertyId)
                    } else null
                }

                val userRes = userDeferred.await()
                val propRes = propertyDeferred.await()
                val memRes = membersDeferred.await()
                val sRes = serviceDeferred.await()

                val profile = if (userRes.isSuccessful && userRes.body()?.code == 1000) {
                    userRes.body()?.result
                } else null

                val property = if (propRes != null && propRes.isSuccessful && propRes.body()?.code == 1000) {
                    propRes.body()?.result
                } else null

                val members = if (memRes != null && memRes.isSuccessful && memRes.body()?.code == 1000) {
                    memRes.body()?.result ?: emptyList()
                } else emptyList()

                val services = if (sRes != null && sRes.isSuccess) {
                    sRes.getOrNull() ?: emptyList()
                } else if (!propertyId.isNullOrBlank()) {
                    RepositoryProvider.servicePriceRepository.getCachedServices(propertyId)
                } else emptyList()

                val resolvedBankName = property?.bankName ?: TokenManager.getBankName() ?: ""
                val resolvedBankAccount = property?.bankAccountNumber ?: TokenManager.getBankAccount() ?: ""
                val resolvedBankHolder = property?.bankAccountHolder ?: ""

                lastLoadTime = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    userProfile = profile,
                    activeProperty = property,
                    members = members,
                    servicePrices = services,
                    bankName = resolvedBankName,
                    bankAccount = resolvedBankAccount,
                    bankAccountHolder = resolvedBankHolder
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Lỗi tải thông tin cài đặt: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateProfile(fullName: String, phone: String?, email: String?) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
        viewModelScope.launch {
            try {
                val req = UserUpdateRequest(
                    fullName = fullName.trim(),
                    phone = phone?.trim()?.ifEmpty { null },
                    email = email?.trim()?.ifEmpty { null }
                )
                val res = RetrofitClient.userApi.updateMyInfo(req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        userProfile = res.body()?.result,
                        successMessage = "Cập nhật thông tin thành công"
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Cập nhật thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Lỗi: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateProperty(
        name: String,
        address: String?,
        description: String?,
        bankName: String?,
        bankAccountNumber: String?,
        bankAccountHolder: String?
    ) {
        val propertyId = TokenManager.getActivePropertyId()
        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Chưa chọn nhà trọ để cập nhật")
            return
        }

        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
        viewModelScope.launch {
            try {
                val req = PropertyRequest(
                    name = name.trim(),
                    address = address?.trim()?.ifEmpty { null },
                    description = description?.trim()?.ifEmpty { null },
                    bankName = bankName?.trim()?.ifEmpty { null },
                    bankAccountNumber = bankAccountNumber?.trim()?.ifEmpty { null },
                    bankAccountHolder = bankAccountHolder?.trim()?.ifEmpty { null }
                )
                val res = RetrofitClient.propertyApi.update(propertyId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    val updated = res.body()?.result
                    if (bankName != null && bankAccountNumber != null) {
                        TokenManager.saveBankInfo(bankName.trim(), bankAccountNumber.trim())
                    }
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        activeProperty = updated,
                        bankName = updated?.bankName ?: "",
                        bankAccount = updated?.bankAccountNumber ?: "",
                        bankAccountHolder = updated?.bankAccountHolder ?: "",
                        successMessage = "Đã cập nhật thông tin nhà trọ & ngân hàng"
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Cập nhật thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun addMember(username: String) {
        val propertyId = TokenManager.getActivePropertyId()
        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Chưa chọn nhà trọ")
            return
        }

        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
        viewModelScope.launch {
            try {
                val req = MemberRequest(username = username.trim(), role = "MANAGER")
                val res = RetrofitClient.propertyApi.addMember(propertyId, req)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "Đã thêm $username làm quản lý nhà trọ"
                    )
                } else {
                    val msg = res.body()?.message ?: "Không tìm thấy tên đăng nhập hoặc đã là thành viên"
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = msg)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun removeMember(userId: String) {
        val propertyId = TokenManager.getActivePropertyId()
        if (propertyId.isNullOrBlank()) return

        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
        viewModelScope.launch {
            try {
                val res = RetrofitClient.propertyApi.removeMember(propertyId, userId)
                if (res.isSuccessful && res.body()?.code == 1000) {
                    loadData(force = true)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "Đã xóa thành viên khỏi nhà trọ"
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Xóa thành viên thất bại: ${res.body()?.message ?: res.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun addServicePrice(name: String, type: String, unit: String?, unitPrice: Double) {
        val propertyId = TokenManager.getActivePropertyId() ?: _uiState.value.activeProperty?.id
        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Vui lòng chọn nhà trọ trước khi thêm giá dịch vụ")
            return
        }

        val resolvedUnit = if (!unit.isNullOrBlank()) {
            unit.trim()
        } else {
            when (type) {
                "ELECTRIC" -> "kWh"
                "WATER" -> "m³"
                "PER_PERSON" -> "người"
                else -> "tháng"
            }
        }

        viewModelScope.launch {
            try {
                val req = ServicePriceRequest(
                    name = name.trim(),
                    type = type,
                    unit = resolvedUnit,
                    unitPrice = unitPrice
                )
                val res = RepositoryProvider.servicePriceRepository.createService(propertyId, req)
                if (res.isSuccess) {
                    val updatedList = RepositoryProvider.servicePriceRepository.getCachedServices(propertyId)
                    _uiState.value = _uiState.value.copy(
                        servicePrices = updatedList,
                        successMessage = "Thêm giá dịch vụ thành công"
                    )
                    loadData(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Thêm dịch vụ thất bại: ${res.exceptionOrNull()?.message}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun updateServicePrice(
        serviceId: String,
        name: String,
        type: String,
        unit: String?,
        unitPrice: Double,
        active: Boolean = true
    ) {
        val propertyId = TokenManager.getActivePropertyId() ?: _uiState.value.activeProperty?.id
        if (propertyId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Vui lòng chọn nhà trọ trước khi cập nhật")
            return
        }

        val resolvedUnit = if (!unit.isNullOrBlank()) {
            unit.trim()
        } else {
            when (type) {
                "ELECTRIC" -> "kWh"
                "WATER" -> "m³"
                "PER_PERSON" -> "người"
                else -> "tháng"
            }
        }

        viewModelScope.launch {
            try {
                val req = ServicePriceRequest(
                    name = name.trim(),
                    type = type,
                    unit = resolvedUnit,
                    unitPrice = unitPrice,
                    active = active
                )
                val res = RepositoryProvider.servicePriceRepository.updateService(propertyId, serviceId, req)
                if (res.isSuccess) {
                    val updatedList = RepositoryProvider.servicePriceRepository.getCachedServices(propertyId)
                    _uiState.value = _uiState.value.copy(
                        servicePrices = updatedList,
                        successMessage = "Cập nhật dịch vụ thành công"
                    )
                    loadData(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Cập nhật dịch vụ thất bại: ${res.exceptionOrNull()?.message}"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun deleteServicePrice(serviceId: String) {
        val propertyId = TokenManager.getActivePropertyId() ?: _uiState.value.activeProperty?.id
        if (propertyId.isNullOrBlank()) return

        viewModelScope.launch {
            try {
                val res = RepositoryProvider.servicePriceRepository.deleteService(propertyId, serviceId)
                if (res.isSuccess) {
                    val updatedList = RepositoryProvider.servicePriceRepository.getCachedServices(propertyId)
                    _uiState.value = _uiState.value.copy(
                        servicePrices = updatedList,
                        successMessage = "Đã xóa dịch vụ"
                    )
                    loadData(force = true)
                } else {
                    _uiState.value = _uiState.value.copy(errorMessage = "Xóa dịch vụ thất bại: ${res.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Lỗi: ${e.localizedMessage}")
            }
        }
    }

    fun logout() {
        val token = TokenManager.getToken()
        viewModelScope.launch {
            if (!token.isNullOrBlank()) {
                try {
                    RetrofitClient.authApi.logout(LogoutRequest(token))
                } catch (_: Exception) {
                }
            }
            TokenManager.clearSession()
            _uiState.value = _uiState.value.copy(isLoggedOut = true)
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
