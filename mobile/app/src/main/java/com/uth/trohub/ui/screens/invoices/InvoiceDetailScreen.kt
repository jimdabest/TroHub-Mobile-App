package com.uth.trohub.ui.screens.invoices

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uth.trohub.data.model.InvoiceResponse
import com.uth.trohub.data.model.PaymentResponse
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
    invoice: InvoiceItemUiModel,
    backendDetail: InvoiceResponse? = null,
    payments: List<PaymentResponse> = emptyList(),
    bankName: String,
    bankAccount: String,
    accountOwner: String,
    onBackClick: () -> Unit,
    onConfirmPayment: (String) -> Unit,
    onGenerateInvoice: (() -> Unit)? = null,
    onAddItem: ((description: String, quantity: Double, unitPrice: Double) -> Unit)? = null,
    onRemoveItem: ((itemId: String) -> Unit)? = null,
    onVoidPayment: ((paymentId: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))
    var showAddItemDialog by remember { mutableStateOf(false) }

    val effectiveTotal = backendDetail?.totalAmount ?: invoice.totalAmount
    val cleanBank = bankName.trim().ifEmpty { "MB" }
    val cleanAcc = bankAccount.trim().ifEmpty { "0838337115" }
    val transferContent = "Phong ${invoice.roomCode} ${invoice.period.replace(" ", "")}"
    val vietQrUrl = "https://img.vietqr.io/image/$cleanBank-$cleanAcc-compact2.png" +
            "?amount=${effectiveTotal.toLong()}" +
            "&addInfo=${java.net.URLEncoder.encode(transferContent, "UTF-8")}" +
            "&accountName=${java.net.URLEncoder.encode(accountOwner, "UTF-8")}"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Chi Tiết Hóa Đơn - P.${invoice.roomCode}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = White)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BackgroundGray)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Thẻ Tổng tiền & Trạng thái thanh toán
            TotalAmountCard(
                invoice = invoice,
                backendDetail = backendDetail,
                formatter = formatter
            )

            // 2. Bảng kê chi tiết các khoản phí
            FeeBreakdownCard(
                invoice = invoice,
                backendDetail = backendDetail,
                formatter = formatter,
                onOpenAddDialog = { showAddItemDialog = true },
                onRemoveItem = onRemoveItem
            )

            // 3. Lịch sử thanh toán đã ghi nhận
            if (payments.isNotEmpty()) {
                PaymentHistoryCard(
                    payments = payments,
                    formatter = formatter,
                    onVoidPayment = onVoidPayment
                )
            }

            // 4. Khung thanh toán VietQR & Thông tin ngân hàng
            VietQrPaymentCard(
                vietQrUrl = vietQrUrl,
                bankName = cleanBank,
                bankAccount = cleanAcc,
                accountOwner = accountOwner,
                amountFormatted = formatter.format(backendDetail?.totalAmount ?: invoice.totalAmount),
                transferContent = transferContent,
                onCopyAccount = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Số tài khoản", cleanAcc))
                    Toast.makeText(context, "Đã sao chép số tài khoản!", Toast.LENGTH_SHORT).show()
                }
            )

            Spacer(Modifier.height(8.dp))

            // 5. Nút hành động: "Lập Hóa Đơn" (nếu chưa lập) hoặc "Xác nhận đã thu" (Confirm Payment)
            if (invoice.realInvoiceId == null && backendDetail == null) {
                if (onGenerateInvoice != null) {
                    Button(
                        onClick = onGenerateInvoice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, tint = White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Lập Hóa Đơn Tháng Này",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = White
                        )
                    }
                }
            } else if (!invoice.isPaid && backendDetail?.status != "PAID") {
                Button(
                    onClick = {
                        onConfirmPayment(invoice.id)
                        Toast.makeText(context, "Đã xác nhận thu tiền phòng ${invoice.roomCode} thành công!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Xác Nhận Đã Thu Tiền Mặt / CK",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = White
                    )
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrimaryGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Hóa đơn này đã hoàn tất thanh toán",
                            color = PrimaryGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddItemDialog) {
        AddInvoiceItemDialog(
            onDismiss = { showAddItemDialog = false },
            onConfirm = { desc, qty, price ->
                onAddItem?.invoke(desc, qty, price)
                showAddItemDialog = false
            }
        )
    }
}

@Composable
private fun TotalAmountCard(
    invoice: InvoiceItemUiModel,
    backendDetail: InvoiceResponse? = null,
    formatter: NumberFormat
) {
    val total = backendDetail?.totalAmount ?: invoice.totalAmount
    val isPaid = (backendDetail?.status == "PAID") || invoice.isPaid

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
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
                        text = "Phòng ${invoice.roomCode} • ${invoice.tenantName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Kỳ thanh toán: ${invoice.period}",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }

                StatusChip(
                    text = if (isPaid) "✓ Đã thu" else "Chờ thanh toán",
                    backgroundColor = if (isPaid) LightMint else AlertBackground,
                    textColor = if (isPaid) PrimaryGreen else AlertRed
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = LightMint)
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "TỔNG THANH TOÁN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                )
                Text(
                    text = try { formatter.format(total) } catch (_: Exception) { "$total đ" },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )
            }
        }
    }
}

@Composable
private fun FeeBreakdownCard(
    invoice: InvoiceItemUiModel,
    backendDetail: InvoiceResponse? = null,
    formatter: NumberFormat,
    onOpenAddDialog: () -> Unit,
    onRemoveItem: ((String) -> Unit)? = null
) {
    val isPaid = (backendDetail?.status == "PAID") || invoice.isPaid

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Receipt, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Bảng Kê Chi Tiết Khoản Phí",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Spacer(Modifier.weight(1f))
                if (!isPaid && invoice.realInvoiceId != null) {
                    TextButton(onClick = onOpenAddDialog) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(15.dp), tint = PrimaryGreen)
                        Spacer(Modifier.width(4.dp))
                        Text("Phát sinh", fontSize = 12.sp, color = PrimaryGreen)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (backendDetail != null && backendDetail.items.isNotEmpty()) {
                backendDetail.items.forEachIndexed { index, item ->
                    val isManual = item.itemType == "ADJUSTMENT" || item.type == "ADJUSTMENT"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${index + 1}. ${item.description}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
                            Spacer(Modifier.height(2.dp))
                            val detailSub = if (item.quantity != null && item.unitPrice != null) {
                                "${item.quantity} x ${formatter.format(item.unitPrice)}"
                            } else {
                                item.type ?: ""
                            }
                            Text(detailSub, fontSize = 11.sp, color = TextSecondary)
                        }
                        Text(formatter.format(item.amount), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (item.amount < 0) AlertRed else TextPrimary)
                        if (isManual && !isPaid && onRemoveItem != null) {
                            IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa", tint = AlertRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (index < backendDetail.items.size - 1) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = LightMint.copy(alpha = 0.6f))
                    }
                }
            } else {
                FeeLineItem("1. Tiền thuê phòng cơ bản", "Cố định theo hợp đồng", formatter.format(invoice.roomRent))
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = LightMint.copy(alpha = 0.6f))
                FeeLineItem(
                    "2. Tiền điện sinh hoạt",
                    "Số cũ: ${invoice.electricOld.toInt()} | Số mới: ${invoice.electricNew.toInt()} (${invoice.electricUsage.toInt()} kWh x ${formatter.format(invoice.electricUnitPrice)})",
                    formatter.format(invoice.electricAmount)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = LightMint.copy(alpha = 0.6f))
                FeeLineItem(
                    "3. Tiền nước sinh hoạt",
                    "Số cũ: ${invoice.waterOld.toInt()} | Số mới: ${invoice.waterNew.toInt()} (${invoice.waterUsage.toInt()} m³ x ${formatter.format(invoice.waterUnitPrice)})",
                    formatter.format(invoice.waterAmount)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = LightMint.copy(alpha = 0.6f))
                FeeLineItem("4. Phí dịch vụ chung", "Rác, Wifi, Dịch vụ khác", formatter.format(invoice.otherServicesAmount))
            }
        }
    }
}

@Composable
private fun PaymentHistoryCard(
    payments: List<PaymentResponse>,
    formatter: NumberFormat,
    onVoidPayment: ((String) -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Payment, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Lịch Sử Ghi Nhận Thanh Toán",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }

            Spacer(Modifier.height(10.dp))

            payments.forEachIndexed { index, payment ->
                val methodLabel = when (payment.method) {
                    "VNPAY" -> "Cổng VNPay Sandbox"
                    "MOMO" -> "Ví MoMo"
                    "BANK_TRANSFER" -> "Chuyển khoản VietQR"
                    "CASH" -> "Tiền mặt"
                    else -> payment.method ?: "Thủ công"
                }
                val isManual = payment.method == "CASH" || payment.method == "BANK_TRANSFER"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LightMint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(methodLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                        Text(
                            text = "Thời gian: ${payment.createdAt?.take(16)?.replace("T", " ") ?: "Vừa xong"}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Text(
                        formatter.format(payment.amount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = PrimaryGreen
                    )
                    if (isManual && onVoidPayment != null) {
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { onVoidPayment(payment.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hủy giao dịch", tint = AlertRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (index < payments.size - 1) {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun FeeLineItem(
    title: String,
    subTitle: String,
    amountFormatted: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subTitle, fontSize = 11.sp, color = TextSecondary)
        }
        Text(amountFormatted, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
    }
}

@Composable
private fun VietQrPaymentCard(
    vietQrUrl: String,
    bankName: String,
    bankAccount: String,
    accountOwner: String,
    amountFormatted: String,
    transferContent: String,
    onCopyAccount: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Quét Mã VietQR Chuyển Khoản",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LightMint.copy(alpha = 0.5f))
                    .border(1.dp, PrimaryGreen.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = vietQrUrl,
                    contentDescription = "Mã VietQR thanh toán",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LightMint.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ngân hàng:", fontSize = 12.sp, color = TextSecondary)
                    Text(bankName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Số tài khoản:", fontSize = 12.sp, color = TextSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bankAccount, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryGreen)
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onCopyAccount, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = PrimaryGreen, modifier = Modifier.size(15.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Chủ tài khoản:", fontSize = 12.sp, color = TextSecondary)
                    Text(accountOwner, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Số tiền:", fontSize = 12.sp, color = TextSecondary)
                    Text(amountFormatted, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PrimaryGreen)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Nội dung CK:", fontSize = 12.sp, color = TextSecondary)
                    Text(transferContent, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun AddInvoiceItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (description: String, quantity: Double, unitPrice: Double) -> Unit
) {
    var description by remember { mutableStateOf("") }
    var quantityStr by remember { mutableStateOf("1") }
    var priceStr by remember { mutableStateOf("") }
    var isDiscount by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDiscount) "Thêm Giảm Trừ Tiền" else "Thêm Khoản Phát Sinh", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isDiscount,
                        onClick = { isDiscount = false },
                        label = { Text("Phí phát sinh (+)") }
                    )
                    FilterChip(
                        selected = isDiscount,
                        onClick = { isDiscount = true },
                        label = { Text("Giảm trừ (-)") }
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Nội dung / Diễn giải (*)") },
                    placeholder = { Text(if (isDiscount) "VD: Giảm giá mùa tựu trường" else "VD: Sửa chữa ống nước hỏng") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quantityStr,
                    onValueChange = { quantityStr = it },
                    label = { Text("Số lượng") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Đơn giá (VNĐ) (*)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val qty = quantityStr.toDoubleOrNull() ?: 1.0
            val price = priceStr.toDoubleOrNull()
            Button(
                onClick = {
                    if (description.isNotBlank() && price != null && price > 0) {
                        val finalPrice = if (isDiscount) -price else price
                        onConfirm(description.trim(), qty, finalPrice)
                    }
                },
                enabled = description.isNotBlank() && priceStr.toDoubleOrNull() != null
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}