package com.uth.trohub.ui.screens.auth

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.ui.screens.auth.LoginViewModel
import com.uth.trohub.ui.theme.*
import com.uth.trohub.util.GoogleAuthHelper

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = viewModel(),
    onLoginSuccess: (String) -> Unit,
    onNavigateToRegister: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var username by remember { mutableStateOf(TokenManager.getLastUsername() ?: "") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showGoogleConfigDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(uiState.loginSuccess, uiState.token) {
        if (uiState.loginSuccess && uiState.token != null) {
            onLoginSuccess(uiState.token!!)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = LightMint,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("🏠", fontSize = 28.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Trọ Hub",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = PrimaryGreen
        )
        Text(
            text = "Hệ thống quản lý nhà trọ thông minh",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it
                viewModel.clearError()
            },
            label = { Text("Email hoặc Tên đăng nhập") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                viewModel.clearError()
            },
            label = { Text("Mật khẩu") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = "Ẩn/hiện mật khẩu")
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = { viewModel.login(username, password) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            enabled = username.isNotBlank() && password.isNotBlank() && !uiState.isLoading
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text("Đăng nhập", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(Modifier.weight(1f), color = BorderSubtle)
            Text("  HOẶC  ", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            HorizontalDivider(Modifier.weight(1f), color = BorderSubtle)
        }

        // Nút Đăng nhập bằng Google
        OutlinedButton(
            onClick = {
                val clientId = TokenManager.getGoogleClientId()
                if (clientId.isBlank()) {
                    showGoogleConfigDialog = true
                } else {
                    GoogleAuthHelper.signIn(
                        context = context,
                        serverClientId = clientId,
                        coroutineScope = coroutineScope,
                        onSuccess = { idToken, email, _ ->
                            viewModel.loginWithGoogle(idToken, email)
                        },
                        onError = { err ->
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            if (err.contains("Developer", ignoreCase = true) || err.contains("cấu hình", ignoreCase = true) || err.contains("Client ID", ignoreCase = true)) {
                                showGoogleConfigDialog = true
                            }
                        }
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
        ) {
            Text("G ", fontWeight = FontWeight.Black, fontSize = 17.sp, color = Color(0xFF4285F4))
            Spacer(Modifier.width(6.dp))
            Text("Đăng nhập bằng tài khoản Google", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onNavigateToRegister) {
            Text("Chưa có tài khoản? Đăng ký ngay")
        }
    }

    if (showGoogleConfigDialog) {
        GoogleConfigDialog(
            initialClientId = TokenManager.getGoogleClientId(),
            onDismiss = { showGoogleConfigDialog = false },
            onSaveAndSignIn = { newClientId ->
                TokenManager.saveGoogleClientId(newClientId)
                showGoogleConfigDialog = false
                GoogleAuthHelper.signIn(
                    context = context,
                    serverClientId = newClientId,
                    coroutineScope = coroutineScope,
                    onSuccess = { idToken, email, _ ->
                        viewModel.loginWithGoogle(idToken, email)
                    },
                    onError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }
}

@Composable
private fun GoogleConfigDialog(
    initialClientId: String,
    onDismiss: () -> Unit,
    onSaveAndSignIn: (String) -> Unit
) {
    var clientIdInput by remember { mutableStateOf(initialClientId) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val sha1 = remember(context) {
        GoogleAuthHelper.getAppSha1Fingerprint(context)
            ?: "06:20:CF:57:5E:B7:09:7B:1F:6C:6D:94:9B:8B:C9:1F:75:79:22:6A"
    }
    val packageName = context.packageName

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("G ", fontWeight = FontWeight.Black, fontSize = 18.sp, color = androidx.compose.ui.graphics.Color(0xFF4285F4))
                Spacer(Modifier.width(6.dp))
                Text("Cấu hình Google Sign-In", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Để kích hoạt đăng nhập bằng Google trên thiết bị, bạn cần tạo OAuth 2.0 Client ID trên Google Cloud Console:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )

                // Package name box
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LightMint.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Package Name:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Text(packageName, fontSize = 12.sp, color = TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(packageName))
                                android.widget.Toast.makeText(context, "Đã sao chép Package Name", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // SHA-1 Fingerprint box
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LightMint.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SHA-1 (Chữ ký APK hiện tại):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Text(sha1, fontSize = 11.sp, color = TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(sha1))
                                android.widget.Toast.makeText(context, "Đã sao chép SHA-1", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = clientIdInput,
                    onValueChange = { clientIdInput = it },
                    label = { Text("Web Client ID") },
                    placeholder = { Text("xxx.apps.googleusercontent.com") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "💡 Lưu ý: Trên Google Cloud Console -> APIs & Services -> Credentials: " +
                        "(1) Tạo Client ID loại 'Web Application' điền vào ô trên; " +
                        "(2) Tạo Client ID loại 'Android' với Package Name và SHA-1 ở trên; " +
                        "(3) Nếu OAuth Consent Screen ở trạng thái Testing, hãy thêm Gmail vào mục Test users.",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    lineHeight = 15.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveAndSignIn(clientIdInput)
                },
                enabled = clientIdInput.isNotBlank()
            ) {
                Text("Lưu & Đăng nhập")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        }
    )
}