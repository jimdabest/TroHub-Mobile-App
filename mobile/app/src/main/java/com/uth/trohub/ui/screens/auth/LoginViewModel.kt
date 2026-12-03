package com.uth.trohub.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.data.model.AuthRequest
import com.uth.trohub.data.model.GoogleLoginRequest
import com.uth.trohub.data.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loginSuccess: Boolean = false,
    val token: String? = null
)

class LoginViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(username: String, pass: String) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val request = AuthRequest(username.trim(), pass)
                val response = RetrofitClient.authApi.login(request)

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.code == 1000) {
                        val token = apiResponse.result?.token
                        if (token != null) {
                            handleAuthSuccess(token, username)
                        }
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            loginSuccess = true,
                            token = token
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = apiResponse?.message ?: "Đăng nhập thất bại (Mã: ${apiResponse?.code})"
                        )
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    var msg = "Tên đăng nhập hoặc mật khẩu không chính xác"
                    if (!errorBody.isNullOrBlank()) {
                        try {
                            val json = JSONObject(errorBody)
                            val code = json.optInt("code", 0)
                            val serverMsg = json.optString("message", "")
                            msg = if (code == 1003 || serverMsg.contains("Chưa đăng nhập")) {
                                "Tên đăng nhập hoặc mật khẩu không chính xác. Vui lòng kiểm tra lại!"
                            } else if (serverMsg.isNotBlank()) {
                                serverMsg
                            } else {
                                "Tên đăng nhập hoặc mật khẩu không chính xác"
                            }
                        } catch (_: Exception) {}
                    }
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
            } catch (e: Exception) {
                val server = TokenManager.BASE_URL
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Không thể kết nối đến máy chủ ($server): ${e.localizedMessage ?: "Vui lòng kiểm tra mạng và thử lại (máy chủ có thể đang khởi động, chờ khoảng 1 phút)."}"
                )
            }
        }
    }

    fun loginWithGoogle(idToken: String, emailHint: String? = null) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val request = GoogleLoginRequest(idToken = idToken)
                val response = RetrofitClient.authApi.loginGoogle(request)

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.code == 1000) {
                        val token = apiResponse.result?.token
                        if (token != null) {
                            handleAuthSuccess(token, emailHint)
                        }
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            loginSuccess = true,
                            token = token
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = apiResponse?.message ?: "Đăng nhập Google thất bại (Mã: ${apiResponse?.code})"
                        )
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    var msg = "Xác thực tài khoản Google không thành công"
                    if (!errorBody.isNullOrBlank()) {
                        try {
                            val json = JSONObject(errorBody)
                            val serverMsg = json.optString("message", "")
                            if (serverMsg.isNotBlank()) msg = serverMsg
                        } catch (_: Exception) {}
                    }
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
            } catch (e: Exception) {
                val server = TokenManager.BASE_URL
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Không thể kết nối đến máy chủ ($server): ${e.localizedMessage ?: "Vui lòng kiểm tra mạng và thử lại (máy chủ có thể đang khởi động, chờ khoảng 1 phút)."}"
                )
            }
        }
    }

    private suspend fun handleAuthSuccess(token: String, username: String?) {
        TokenManager.saveToken(token)
        if (!username.isNullOrBlank()) {
            TokenManager.saveLastUsername(username.trim())
        }

        try {
            val propRes = RetrofitClient.propertyApi.listMine()
            val properties = propRes.body()?.result
            if (!properties.isNullOrEmpty()) {
                TokenManager.setUserMode(TokenManager.MODE_LANDLORD)
                val currentActive = TokenManager.getActivePropertyId()
                if (currentActive == null || properties.none { it.id == currentActive }) {
                    val first = properties.first()
                    TokenManager.saveActiveProperty(first.id, first.name)
                }
            } else {
                // Tài khoản mới đăng ký hoặc chưa sở hữu/quản lý nhà trọ -> mặc định là Khách thuê trước
                TokenManager.setUserMode(TokenManager.MODE_TENANT)
            }
        } catch (_: Exception) {
            if (TokenManager.getUserMode() != TokenManager.MODE_LANDLORD) {
                TokenManager.setUserMode(TokenManager.MODE_TENANT)
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}