package com.uth.trohub.util

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Helper class quản lý xác thực tài khoản Google sử dụng Android Credential Manager API.
 */
object GoogleAuthHelper {

    fun signIn(
        context: Context,
        serverClientId: String,
        coroutineScope: CoroutineScope,
        onSuccess: (idToken: String, email: String, displayName: String?) -> Unit,
        onError: (message: String) -> Unit,
        onCancel: () -> Unit = {}
    ) {
        if (serverClientId.isBlank()) {
            onError("Chưa thiết lập Google Web Client ID. Vui lòng cấu hình Web Client ID từ Google Cloud Console.")
            return
        }

        coroutineScope.launch {
            try {
                val credentialManager = CredentialManager.create(context)

                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    request = request,
                    context = context
                )

                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    val email = googleIdTokenCredential.id
                    val displayName = googleIdTokenCredential.displayName

                    withContext(Dispatchers.Main) {
                        onSuccess(idToken, email, displayName)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onError("Không nhận diện được phản hồi xác thực Google.")
                    }
                }
            } catch (e: GetCredentialCancellationException) {
                withContext(Dispatchers.Main) {
                    onCancel()
                }
            } catch (e: GetCredentialException) {
                withContext(Dispatchers.Main) {
                    val msg = when {
                        e.message?.contains("16") == true || e.message?.contains("cancelled", ignoreCase = true) == true ->
                            "Đã hủy chọn tài khoản Google"
                        e.message?.contains("10") == true || e.message?.contains("Developer", ignoreCase = true) == true ->
                            "Lỗi cấu hình Google (Developer Error 10): Vui lòng kiểm tra SHA-1 và Web Client ID trên Google Cloud Console."
                        else ->
                            "Lỗi đăng nhập Google: ${e.localizedMessage ?: "Vui lòng thử lại"}"
                    }
                    onError(msg)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError("Lỗi không xác định: ${e.localizedMessage}")
                }
            }
        }
    }
}
