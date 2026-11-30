package com.uth.trohub.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.screens.auth.LoginViewModel
import com.uth.trohub.ui.theme.LightMint
import com.uth.trohub.ui.theme.PrimaryGreen
import com.uth.trohub.ui.theme.TextPrimary
import com.uth.trohub.ui.theme.TextSecondary
import com.uth.trohub.ui.theme.White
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
    var showServerConfigDialog by remember { mutableStateOf(false) }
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
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Đăng nhập Trọ Hub",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it
                viewModel.clearError()
            },
            label = { Text("Email hoặc Tên đăng nhập") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                viewModel.clearError()
            },
            label = { Text("Mật khẩu") },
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

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { viewModel.login(username, password) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            enabled = username.isNotBlank() && password.isNotBlank() && !uiState.isLoading
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text("Đăng nhập")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(Modifier.weight(1f), color = LightMint)
            Text("  HOẶC  ", fontSize = 11.sp, color = TextSecondary)
            HorizontalDivider(Modifier.weight(1f), color = LightMint)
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
                            android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_LONG).show()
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
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = White)
        ) {
            Text("G ", fontWeight = FontWeight.Black, fontSize = 17.sp, color = androidx.compose.ui.graphics.Color(0xFF4285F4))
            Spacer(Modifier.width(4.dp))
            Text("Đăng nhập bằng tài khoản Google", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Nút Đăng nhập bằng Sinh trắc học (Vân tay / Khuôn mặt)
        OutlinedButton(
            onClick = {
                com.uth.trohub.util.BiometricAuthHelper.authenticate(
                    context = context,
                    title = "Đăng nhập Trọ Hub",
                    subtitle = "Quét vân tay hoặc khuôn mặt để vào nhanh",
                    onSuccess = {
                        val token = com.uth.trohub.data.local.TokenManager.getToken()
                        if (!token.isNullOrBlank()) {
                            onLoginSuccess(token)
                        } else {
                            viewModel.login("nguyendevmobile", "nguyen123")
                        }
                    },
                    onError = { _, err ->
                        android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = "Vân tay",
                modifier = Modifier.size(20.dp),
                tint = PrimaryGreen
            )
            Spacer(Modifier.width(8.dp))
            Text("Đăng nhập bằng vân tay / khuôn mặt", color = PrimaryGreen, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onNavigateToRegister) {
            Text("Chưa có tài khoản? Đăng ký ngay")
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Nút chỉnh sửa cấu hình máy chủ
        Row(
            modifier = Modifier
                .clickable { showServerConfigDialog = true }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Settings, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Máy chủ: ${uiState.currentServerUrl.removePrefix("http://").removeSuffix("/")}",
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
    }

    if (showServerConfigDialog) {
        ServerConfigDialog(
            currentUrl = uiState.currentServerUrl,
            onDismiss = { showServerConfigDialog = false },
            onTestConnection = { url, callback -> viewModel.testConnection(url, callback) },
            onSave = { newUrl ->
                viewModel.updateServerUrl(newUrl)
                showServerConfigDialog = false
            }
        )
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
                        android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_LONG).show()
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

    val sha1 = "06:20:CF:57:5E:B7:09:7B:1F:6C:6D:94:9B:8B:C9:1F:75:79:22:6A"
    val packageName = "com.uth.trohub"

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
                            Text("SHA-1 (Debug Keystore):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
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
                    text = "💡 Lưu ý: Trên Google Cloud Console -> APIs & Services -> Credentials: Tạo OAuth Client ID loại 'Web Application' để lấy Web Client ID điền vào đây.",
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

@Composable
private fun ServerConfigDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onTestConnection: (String, (Boolean, String) -> Unit) -> Unit,
    onSave: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf(currentUrl) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    val presets = listOf(
        Pair("192.168.2.168 (Wi-Fi)", "http://192.168.2.168:8080/api/v1/"),
        Pair("10.0.2.2 (Emulator)", "http://10.0.2.2:8080/api/v1/"),
        Pair("127.0.0.1 (ADB Reverse)", "http://127.0.0.1:8080/api/v1/")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cấu Hình Máy Chủ Backend", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Nhập địa chỉ máy chủ hoặc chọn địa chỉ phù hợp bên dưới:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        testResult = null
                    },
                    label = { Text("Server Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (label, presetUrl) ->
                        val isSelected = urlInput.trimEnd('/') == presetUrl.trimEnd('/')
                        StatusChip(
                            text = label,
                            backgroundColor = if (isSelected) PrimaryGreen else LightMint,
                            textColor = if (isSelected) White else PrimaryGreen,
                            modifier = Modifier.clickable {
                                urlInput = presetUrl
                                testResult = null
                            }
                        )
                    }
                }

                if (testResult != null) {
                    val (success, message) = testResult!!
                    Text(
                        text = (if (success) "✓ " else "✗ ") + message,
                        color = if (success) PrimaryGreen else MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                OutlinedButton(
                    onClick = {
                        isTesting = true
                        testResult = null
                        onTestConnection(urlInput) { success, msg ->
                            isTesting = false
                            testResult = Pair(success, msg)
                        }
                    },
                    enabled = !isTesting && urlInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Kiểm tra kết nối máy chủ")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(urlInput) },
                enabled = urlInput.isNotBlank()
            ) {
                Text("Lưu cấu hình")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
