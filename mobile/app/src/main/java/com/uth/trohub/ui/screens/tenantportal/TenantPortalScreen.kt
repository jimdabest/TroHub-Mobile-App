package com.uth.trohub.ui.screens.tenantportal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uth.trohub.data.model.InvoiceResponse
import com.uth.trohub.data.model.InvoiceSummaryResponse
import com.uth.trohub.data.model.TenantContractResponse
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TenantPortalScreen(
    viewModel: TenantPortalViewModel = viewModel(),
    onSwitchToLandlord: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))

    var inputCode by remember { mutableStateOf("") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var paymentWebViewUrl by remember { mutableStateOf<String?>(null) }

    // Tự động làm mới dữ liệu khi người dùng quay lại màn hình từ trình duyệt hoặc app khác
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Cổng Khách Thuê",
                            fontWeight = FontWeight.Bold,
                            color = White
                        )
                    }
                },
                actions = {
                    // Nút chuyển nhanh sang chế độ Chủ nhà trọ
                    FilledTonalButton(
                        onClick = onSwitchToLandlord,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = White,
                            contentColor = PrimaryGreen
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(Icons.Default.HomeWork, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Là chủ trọ?", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Đăng xuất", tint = White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryGreen)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(LightMint),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Thông báo lỗi nếu có
            if (uiState.errorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertBackground),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.errorMessage ?: "",
                                color = AlertRed,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearMessages(); viewModel.loadData() }) {
                                Text("Thử lại", color = AlertRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Thông báo thành công nếu có
            if (uiState.successMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = White),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrimaryGreen)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = uiState.successMessage ?: "",
                                color = PrimaryGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 1. NẾU CHƯA LIÊN KẾT PHÒNG TRỌ
            if (!uiState.isLinked && !uiState.isLoading) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(60.dp).background(LightMint, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(32.dp))
                            }

                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Kết Nối Phòng Trọ Của Bạn",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Nhập mã mời do chủ trọ cấp để theo dõi thông tin thuê phòng, tiền điện nước và nhận hóa đơn hàng tháng.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(18.dp))
                            OutlinedTextField(
                                value = inputCode,
                                onValueChange = { inputCode = it.uppercase() },
                                label = { Text("Nhập mã mời (VD: ABCD-1234)") },
                                placeholder = { Text("Mã 8 ký tự") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )

                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    viewModel.linkRoom(inputCode) { success ->
                                        if (success) inputCode = ""
                                    }
                                },
                                enabled = inputCode.isNotBlank() && !uiState.isLinking,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                if (uiState.isLinking) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = White, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Đang liên kết...")
                                } else {
                                    Icon(Icons.Default.Link, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Liên Kết Phòng Trọ", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Card chuyển sang làm chủ trọ
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onSwitchToLandlord)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp).background(LightMint, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Apartment, contentDescription = null, tint = PrimaryGreen)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Bạn là Chủ Nhà Trọ?", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                Text("Bấm vào đây để chuyển sang giao diện quản lý khu trọ và lập hóa đơn", fontSize = 12.sp, color = TextSecondary)
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = PrimaryGreen)
                        }
                    }
                }
            }

            // 2. NẾU ĐÃ LIÊN KẾT PHÒNG TRỌ
            if (uiState.isLinked) {
                // Thẻ thông tin phòng đang thuê
                val contract = uiState.currentContract
                if (contract != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = White),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = contract.propertyName ?: "Khu nhà trọ",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = contract.propertyAddress ?: "Địa chỉ trọ",
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    StatusChip(
                                        text = "Đang thuê",
                                        backgroundColor = LightMint,
                                        textColor = PrimaryGreen
                                    )
                                }

                                Spacer(Modifier.height(12.dp))
                                HorizontalDivider(color = LightMint.copy(alpha = 0.6f))
                                Spacer(Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Phòng của bạn", fontSize = 11.sp, color = TextSecondary)
                                        Text(
                                            "Phòng ${contract.roomCode ?: "N/A"}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = PrimaryGreen
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Tiền phòng hàng tháng", fontSize = 11.sp, color = TextSecondary)
                                        Text(
                                            formatter.format(contract.monthlyRent ?: 0.0),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                if (!contract.bankAccountNumber.isNullOrBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Chủ trọ: ${contract.bankAccountHolder ?: "Chủ trọ"} • ${contract.bankName ?: "MB"} - ${contract.bankAccountNumber}",
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tiêu đề danh sách hóa đơn
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hóa Đơn & Tiền Phòng",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        if (uiState.unpaidInvoicesCount > 0) {
                            Text(
                                text = "Cần nộp: ${formatter.format(uiState.totalUnpaidAmount)}",
                                color = AlertRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Danh sách hóa đơn
                if (uiState.invoices.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Hiện chưa có hóa đơn nào cho phòng của bạn.",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp).fillMaxWidth()
                            )
                        }
                    }
                } else {
                    items(uiState.invoices) { invoice ->
                        TenantInvoiceCard(
                            invoice = invoice,
                            formatter = formatter,
                            onClick = { viewModel.loadInvoiceDetail(invoice) }
                        )
                    }
                }

                // Nút chuyển chế độ dành cho chủ trọ ở cuối
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSwitchToLandlord,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.HomeWork, contentDescription = null, tint = PrimaryGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Chuyển sang Chế độ Chủ Nhà Trọ", color = PrimaryGreen, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    // BOTTOM SHEET HOẶC DIALOG XEM CHI TIẾT HÓA ĐƠN & QUÉT VIETQR / VNPAY
    if (uiState.selectedInvoiceDetail != null) {
        val detail = uiState.selectedInvoiceDetail!!
        TenantInvoiceDetailDialog(
            invoice = detail,
            contract = uiState.currentContract,
            formatter = formatter,
            onDismiss = { viewModel.dismissInvoiceDetail() },
            onPayWithVnPay = { invId ->
                viewModel.createVnPayPayment(
                    invoiceId = invId,
                    onError = { errorMsg ->
                        Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
                    },
                    onUrlReady = { url ->
                        paymentWebViewUrl = url
                    }
                )
            }
        )
    }

    // MÀN HÌNH NHẬP THẺ VNPAY TRỰC TIẾP TRONG APP (WEBVIEW)
    if (paymentWebViewUrl != null) {
        PaymentWebViewDialog(
            url = paymentWebViewUrl!!,
            onDismiss = { paymentWebViewUrl = null },
            onPaymentSuccess = {
                paymentWebViewUrl = null
                viewModel.dismissInvoiceDetail()
                viewModel.loadData()
                Toast.makeText(context, "🎉 Thanh toán hóa đơn thành công!", Toast.LENGTH_LONG).show()
            }
        )
    }
}

@Composable
private fun TenantInvoiceCard(
    invoice: InvoiceSummaryResponse,
    formatter: NumberFormat,
    onClick: () -> Unit
) {
    val isPaid = invoice.status == "PAID"
    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).background(if (isPaid) LightMint else AlertBackground, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = null,
                            tint = if (isPaid) PrimaryGreen else AlertRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Kỳ: ${invoice.period}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        if (!invoice.dueDate.isNullOrBlank()) {
                            Text(
                                text = "Hạn nộp: ${invoice.dueDate}",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }

                StatusChip(
                    text = if (isPaid) "✓ Đã nộp" else "Chờ nộp tiền",
                    backgroundColor = if (isPaid) LightMint else AlertBackground,
                    textColor = if (isPaid) PrimaryGreen else AlertRed
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = LightMint.copy(alpha = 0.6f))
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Số tiền cần đóng", fontSize = 11.sp, color = TextSecondary)
                    Text(
                        formatter.format(invoice.totalAmount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (isPaid) PrimaryGreen else AlertRed
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Xem chi tiết & Mã QR", fontSize = 12.sp, color = PrimaryGreen, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TenantInvoiceDetailDialog(
    invoice: InvoiceResponse,
    contract: TenantContractResponse?,
    formatter: NumberFormat,
    onDismiss: () -> Unit,
    onPayWithVnPay: (String) -> Unit
) {
    val context = LocalContext.current
    val bankName = contract?.bankName ?: "MB"
    val bankAccount = contract?.bankAccountNumber ?: "0838337115"
    val accountOwner = contract?.bankAccountHolder ?: "Chu Tro"
    val transferContent = "Phong ${invoice.roomCode ?: "101"} ${invoice.period.replace("-", "")}"

    val vietQrUrl = "https://img.vietqr.io/image/$bankName-$bankAccount-compact2.png" +
            "?amount=${invoice.totalAmount.toLong()}" +
            "&addInfo=${java.net.URLEncoder.encode(transferContent, "UTF-8")}" +
            "&accountName=${java.net.URLEncoder.encode(accountOwner, "UTF-8")}"

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) {
                Text("Đóng")
            }
        },
        title = {
            Text(
                "Chi Tiết Hóa Đơn - ${invoice.period}",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Trạng thái
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Trạng thái:", fontSize = 13.sp, color = TextSecondary)
                    StatusChip(
                        text = if (invoice.status == "PAID") "Đã thanh toán" else "Chưa thanh toán",
                        backgroundColor = if (invoice.status == "PAID") LightMint else AlertBackground,
                        textColor = if (invoice.status == "PAID") PrimaryGreen else AlertRed
                    )
                }

                HorizontalDivider(color = LightMint)

                // Bảng kê từng mục
                Text("Bảng kê chi tiết chi phí:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                if (invoice.items.isNotEmpty()) {
                    invoice.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.description, fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                                if (item.quantity != null && item.unitPrice != null) {
                                    Text(
                                        "${item.quantity} x ${formatter.format(item.unitPrice)}",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Text(formatter.format(item.amount), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tiền phòng & Phí dịch vụ", fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(formatter.format(invoice.totalAmount), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                }

                HorizontalDivider(color = LightMint)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tổng cộng:", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                    Text(formatter.format(invoice.totalAmount), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PrimaryGreen)
                }

                // Mã VietQR nếu chưa thanh toán
                if (invoice.status != "PAID") {
                    Spacer(Modifier.height(4.dp))
                    Text("Quét mã VietQR để thanh toán:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)

                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, PrimaryGreen.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = vietQrUrl,
                            contentDescription = "VietQR",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LightMint, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("STK: $bankAccount ($bankName)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryGreen)
                        Text("Chủ TK: $accountOwner", fontSize = 12.sp, color = TextPrimary)
                        Text("Nội dung: $transferContent", fontSize = 12.sp, color = TextSecondary)
                    }

                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Số tài khoản", bankAccount))
                            Toast.makeText(context, "Đã sao chép số tài khoản!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sao chép số tài khoản", fontSize = 12.sp)
                    }

                    // Nút thanh toán Online qua Cổng VNPay Sandbox
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { onPayWithVnPay(invoice.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, tint = White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Thanh toán Online qua Cổng VNPay", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    )
}

/**
 * Trình duyệt nhúng WebView cho phép thanh toán VNPay Sandbox trực tiếp trong ứng dụng
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentWebViewDialog(
    url: String,
    onDismiss: () -> Unit,
    onPaymentSuccess: () -> Unit
) {
    var isSuccessHandled by remember { mutableStateOf(false) }
    var webProgress by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Thanh toán VNPay Sandbox",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = White
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Đóng", tint = White)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                                onDismiss()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Không mở được trình duyệt: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = "Mở bằng Chrome", tint = White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryGreen)
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // 1. Kích hoạt Cookie & Cookie bên thứ 3 (Bắt buộc cho VNPay session & OTP)
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            // 2. Cấu hình WebSettings tối ưu cho Cổng thanh toán
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(true)
                                allowFileAccess = true
                                allowContentAccess = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                // Bỏ chuỗi định danh '; wv' để tránh bị anti-bot của VNPay hạn chế
                                userAgentString = userAgentString.replace("; wv", "")
                            }

                            // 3. WebChromeClient hỗ trợ Alert, Confirm và Popup Window của ngân hàng
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    webProgress = newProgress
                                }

                                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                    result?.confirm()
                                    return true
                                }

                                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                    result?.confirm()
                                    return true
                                }

                                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
                                    val newWebView = WebView(view!!.context)
                                    newWebView.settings.javaScriptEnabled = true
                                    newWebView.webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                            view.loadUrl(req?.url.toString())
                                            return true
                                        }
                                    }
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                                    transport?.webView = newWebView
                                    resultMsg?.sendToTarget()
                                    return true
                                }
                            }

                            // 4. WebViewClient xử lý chuyển hướng và bắt kết quả
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val reqUrl = request?.url?.toString() ?: return false
                                    if (reqUrl.startsWith("trohub://payment-result")) {
                                        if (!isSuccessHandled) {
                                            isSuccessHandled = true
                                            onPaymentSuccess()
                                        }
                                        return true
                                    }
                                    return false
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                    handler?.proceed()
                                }

                                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                    super.onPageFinished(view, finishedUrl)
                                    // Bắt sự kiện khi VNPay chuyển về trang kết quả thanh toán của Backend
                                    if (finishedUrl?.contains("/payments/vnpay/return") == true) {
                                        if (!isSuccessHandled) {
                                            isSuccessHandled = true
                                            // Chờ 1.2s để Backend hoàn tất ghi nhận giao dịch vào DB
                                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                onPaymentSuccess()
                                            }, 1200)
                                        }
                                    }
                                }
                            }

                            loadUrl(url)
                        }
                    }
                )

                if (webProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { webProgress / 100f },
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                        color = PrimaryGreen
                    )
                }
            }
        }
    }
}
