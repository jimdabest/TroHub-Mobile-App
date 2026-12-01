package com.uth.trohub.data.repository

import com.google.gson.JsonParser
import retrofit2.Response

sealed class Resource<out T> {
    data class Success<out T>(val data: T, val isFromCache: Boolean = false) : Resource<T>()
    data class Error<out T>(val message: String, val cachedData: T? = null) : Resource<T>()
    data class Loading<out T>(val cachedData: T? = null) : Resource<T>()
}

fun <T> Response<T>.getErrorMessage(defaultMsg: String = "Lỗi xử lý"): String {
    return try {
        val errorString = errorBody()?.string()
        if (!errorString.isNullOrBlank()) {
            val json = JsonParser.parseString(errorString).asJsonObject
            json.get("message")?.asString ?: json.get("error")?.asString ?: defaultMsg
        } else {
            defaultMsg
        }
    } catch (_: Exception) {
        defaultMsg
    }
}

fun Throwable.toUserFriendlyMessage(defaultMsg: String = "Lỗi kết nối máy chủ"): String {
    return when (this) {
        is java.net.UnknownHostException, is java.net.ConnectException ->
            "Không thể kết nối đến máy chủ. Vui lòng kiểm tra WiFi hoặc cấu hình IP máy chủ."
        is java.net.SocketTimeoutException ->
            "Hết thời gian chờ phản hồi từ máy chủ."
        else -> localizedMessage ?: defaultMsg
    }
}

