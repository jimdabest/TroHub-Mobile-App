package com.uth.trohub.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Helper class quản lý xác thực tài khoản Google sử dụng Android Credential Manager API.
 */
object GoogleAuthHelper {

    fun getAppSha1Fingerprint(context: Context): String? {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun requestWithGoogleIdOption(
        credentialManager: CredentialManager,
        context: Context,
        serverClientId: String
    ): GetCredentialResponse {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return credentialManager.getCredential(request = request, context = context)
    }

    private suspend fun requestWithSignInButtonOption(
        credentialManager: CredentialManager,
        context: Context,
        serverClientId: String
    ): GetCredentialResponse {
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()
        return credentialManager.getCredential(request = request, context = context)
    }

    fun signIn(
        context: Context,
        serverClientId: String,
        coroutineScope: CoroutineScope,
        onSuccess: (idToken: String, email: String, displayName: String?) -> Unit,
        onError: (message: String) -> Unit,
        onCancel: () -> Unit = {}
    ) {
        val cleanClientId = serverClientId.trim()
        if (cleanClientId.isBlank()) {
            onError("Chưa thiết lập Google Web Client ID. Vui lòng cấu hình Web Client ID từ Google Cloud Console.")
            return
        }

        coroutineScope.launch {
            try {
                val credentialManager = CredentialManager.create(context)

                // Thử GetSignInWithGoogleOption trước cho nút bấm tường minh; nếu lỗi thì fallback sang GetGoogleIdOption
                val result = try {
                    requestWithSignInButtonOption(credentialManager, context, cleanClientId)
                } catch (e: NoCredentialException) {
                    requestWithGoogleIdOption(credentialManager, context, cleanClientId)
                } catch (e: GetCredentialException) {
                    if (e is GetCredentialCancellationException) throw e
                    requestWithGoogleIdOption(credentialManager, context, cleanClientId)
                }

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
            } catch (e: NoCredentialException) {
                val sha1 = getAppSha1Fingerprint(context) ?: "Không xác định"
                withContext(Dispatchers.Main) {
                    onError(
                        "Không tìm thấy tài khoản Google khả dụng (NoCredentialException). " +
                            "Vui lòng kiểm tra: (1) Máy đã đăng nhập Google chưa, " +
                            "(2) Cấu hình SHA-1 ($sha1) trên Google Cloud Console, " +
                            "(3) Thêm email thử nghiệm nếu OAuth đang ở chế độ Testing."
                    )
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
